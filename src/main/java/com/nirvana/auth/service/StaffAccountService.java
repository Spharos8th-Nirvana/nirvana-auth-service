package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.staff.CreateStaffAccountCommand;
import com.nirvana.auth.dto.staff.CreateStaffAccountResult;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.StaffCreationRedisRepository;
import com.nirvana.auth.repository.StaffCreationRedisRepository.Reservation;
import com.nirvana.auth.service.OperatorMembershipGateway.Membership;
import java.util.Locale;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 사찰 직원 운영자 계정 (AUTH-65~70). 역할과 소속은 Member가 가지고(AUTH-34), Auth는 로그인 계정만 다룬다.
 */
@Slf4j
@Service
public class StaffAccountService {
    private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 100;

    private final OperatorAccountRepository accounts;
    private final StaffCreationRedisRepository creations;
    private final OperatorMembershipGateway memberships;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final TransactionTemplate transactions;

    public StaffAccountService(OperatorAccountRepository accounts, StaffCreationRedisRepository creations,
                               OperatorMembershipGateway memberships, PasswordEncoder passwordEncoder,
                               SessionService sessions, PlatformTransactionManager transactionManager) {
        this.accounts = accounts;
        this.creations = creations;
        this.memberships = memberships;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.transactions = new TransactionTemplate(transactionManager);
        this.transactions.setTimeout(10);
    }

    /**
     * Member의 직원 추가 요청으로 ACTIVE 운영자 계정을 만든다 (AUTH-65~67).
     * 같은 멱등 키로 다시 오면 처음 만든 계정을 돌려준다. 계정 저장 전에 실패했으면 그때 만든다.
     *
     * @throws BusinessException 멱등 키가 비었거나 너무 길면 VALIDATION_FAILED, 같은 키에 다른 이메일이면
     *                           IDEMPOTENCY_CONFLICT, 이메일이 다른 운영자 계정에 있으면 EMAIL_ALREADY_USED
     */
    public CreateStaffAccountResult create(CreateStaffAccountCommand command) {
        String key = command.idempotencyKey();
        if (key == null || key.isBlank() || key.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }
        String email = command.email().strip().toLowerCase(Locale.ROOT);
        Reservation reservation = creations.reserve(key, new Reservation(UUID.randomUUID().toString(), email));
        if (!reservation.email().equals(email)) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT);
        }

        OperatorAccount account = accounts.findByEmail(email)
                .map(existing -> requireReserved(existing, reservation))
                .orElseGet(() -> save(reservation, command.password(), command.name()));
        return new CreateStaffAccountResult(account.getUuid(), account.getStatus());
    }

    /**
     * 소속 해제된 직원 계정을 지우고 모든 세션을 끊는다 (AUTH-68·69). 세션을 끊지 못하면 계정도 지우지 않는다.
     *
     * @throws BusinessException 이미 없는 계정이면 OPERATOR_NOT_FOUND(Member는 삭제 완료로 처리)
     */
    public void delete(String operatorUuid) {
        transactions.executeWithoutResult(status -> {
            if (accounts.deleteByUuid(operatorUuid) == 0) {
                throw new BusinessException(ErrorCode.OPERATOR_NOT_FOUND);
            }
            long revoked = sessions.revokeAllSessions(operatorUuid);
            log.info("Staff account deleted. operatorUuid={} revokedSessions={}", operatorUuid, revoked);
        });
    }

    /**
     * OWNER가 본인 사찰 직원의 비밀번호를 새로 정한다 (AUTH-70). Member의 최신 소속으로 권한을 확인하고,
     * 직원의 기존 세션을 모두 끊는다. 세션을 끊지 못하면 비밀번호도 바꾸지 않는다.
     *
     * @throws BusinessException 호출자가 사찰 OWNER가 아니거나 대상이 같은 사찰의 OWNER 아닌 직원이 아니면 FORBIDDEN,
     *                           대상 계정이 없으면 OPERATOR_NOT_FOUND, Member를 부를 수 없으면 SERVICE_UNAVAILABLE
     */
    public void resetPassword(String ownerUuid, String staffUuid, String newPassword) {
        if (ownerUuid.equals(staffUuid)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        Membership owner = memberships.find(ownerUuid).filter(Membership::isOwner)
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
        if (!accounts.existsByUuid(staffUuid)) {
            throw new BusinessException(ErrorCode.OPERATOR_NOT_FOUND);
        }
        memberships.find(staffUuid)
                .filter(staff -> staff.templeUuid().equals(owner.templeUuid()) && !staff.isOwner())
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));

        String newHash = passwordEncoder.encode(newPassword);
        transactions.executeWithoutResult(status -> {
            OperatorAccount staff = accounts.findByUuidForUpdate(staffUuid)
                    .orElseThrow(() -> new BusinessException(ErrorCode.OPERATOR_NOT_FOUND));
            long revoked = sessions.revokeAllSessions(staffUuid);
            staff.changePasswordHash(newHash);
            log.info("Staff password reset. ownerUuid={} operatorUuid={} revokedSessions={}",
                    ownerUuid, staffUuid, revoked);
        });
    }

    private OperatorAccount save(Reservation reservation, String password, String name) {
        var account = OperatorAccount.staff(reservation.operatorUuid(), reservation.email(),
                passwordEncoder.encode(password), name);
        try {
            return accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            // 같은 이메일이 동시에 저장됐다. 이 키로 만든 계정이면 재시도로 본다.
            return accounts.findByEmail(reservation.email())
                    .map(existing -> requireReserved(existing, reservation))
                    .orElseThrow(() -> exception);
        }
    }

    private static OperatorAccount requireReserved(OperatorAccount account, Reservation reservation) {
        if (!account.getUuid().equals(reservation.operatorUuid())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
        }
        return account;
    }
}
