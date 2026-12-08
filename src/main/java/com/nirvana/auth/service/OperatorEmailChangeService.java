package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import java.util.Locale;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 로그인한 사찰 운영자(OWNER·직원) 본인의 로그인 이메일 변경 (AUTH-105). 일반 회원 이메일 변경(AUTH-72)과 같은 규칙:
 * 새 이메일 인증 → 운영자 계정 안에서 중복 재확인 → 변경, 요청한 브라우저 세션만 남기고 나머지 세션을 끊는다.
 */
@Slf4j
@Service
public class OperatorEmailChangeService {
    private final OperatorEmailChangeVerification verification;
    private final OperatorAccountRepository accounts;
    private final SessionService sessions;
    private final TransactionTemplate transaction;

    public OperatorEmailChangeService(OperatorEmailChangeVerification verification, OperatorAccountRepository accounts,
                                      SessionService sessions, PlatformTransactionManager transactionManager) {
        this.verification = verification;
        this.accounts = accounts;
        this.sessions = sessions;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setTimeout(10);
    }

    /**
     * 새 이메일로 인증번호를 보낸다.
     *
     * @throws BusinessException 계정이 없으면 UNAUTHORIZED, 다른 운영자 계정(본인 포함)이 쓰는 이메일이면 EMAIL_ALREADY_USED
     */
    public void sendCode(String operatorUuid, String email) {
        requireAccount(operatorUuid);
        String address = normalize(email);
        requireAvailable(address);
        verification.sendChangeCode(operatorUuid, address);
    }

    /**
     * 인증번호를 확인하고 이 계정·이 이메일에만 쓸 수 있는 증빙을 준다.
     *
     * @throws BusinessException 계정이 없으면 UNAUTHORIZED, 번호가 틀리면 INVALID_EMAIL_VERIFICATION_CODE
     */
    public UUID verifyCode(String operatorUuid, String email, String code) {
        requireAccount(operatorUuid);
        return verification.verifyChangeCode(operatorUuid, normalize(email), code);
    }

    /**
     * 증빙을 확인하고 이메일을 바꾼 뒤 currentSid를 뺀 나머지 세션을 끊는다. 세션을 끊지 못하면 이메일도 그대로다.
     *
     * @throws BusinessException 증빙이 없거나 맞지 않으면 INVALID_EMAIL_VERIFICATION_TOKEN, 계정이 없으면 UNAUTHORIZED,
     *                           그사이 다른 운영자가 쓴 이메일이면 EMAIL_ALREADY_USED
     */
    public String change(String operatorUuid, String currentSid, String email, UUID token) {
        String address = normalize(email);
        try {
            return verification.withVerifiedChange(operatorUuid, address, token, () -> transaction.execute(status -> {
                OperatorAccount account = accounts.findByUuidForUpdate(operatorUuid)
                        .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
                requireAvailable(address);
                account.changeEmail(address);
                accounts.flush();
                long revoked = sessions.revokeOtherSessions(operatorUuid, currentSid);
                log.info("Operator email changed. operatorUuid={} revokedSessions={}", operatorUuid, revoked);
                return account.getEmail();
            }));
        } catch (DataIntegrityViolationException exception) {
            requireAvailable(address);
            throw exception;
        }
    }

    private void requireAccount(String operatorUuid) {
        if (!accounts.existsByUuid(operatorUuid)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }

    private void requireAvailable(String email) {
        if (accounts.findByEmail(email).isPresent()) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
        }
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
