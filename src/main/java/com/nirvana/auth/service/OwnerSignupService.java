package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** 사찰 OWNER 가입 (AUTH-59~62). 이메일 인증 → 심사 대기 계정 저장 → Temple 심사 접수. */
@Service
@RequiredArgsConstructor
public class OwnerSignupService {
    private final OperatorAccountRepository accounts;
    private final PasswordEncoder passwords;
    private final OwnerReviewGateway reviews;
    private final OperatorSignupEmailVerificationService emailVerification;

    /**
     * 운영자 계정 기준으로 이메일 중복을 확인하고 인증번호를 보낸다(AUTH-04·09).
     * 심사 대기 계정은 Temple 접수 실패 뒤 다시 신청할 수 있어야 하므로 막지 않는다.
     */
    public void sendEmailCode(String email) {
        accounts.findByEmail(email.toLowerCase(Locale.ROOT))
                .filter(account -> account.getStatus() != OperatorAccount.Status.PENDING_APPROVAL)
                .ifPresent(account -> {
                    throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
                });
        emailVerification.sendCode(email);
    }

    /** 운영자 인증 토큰은 계정 저장과 심사 접수가 모두 성공했을 때만 사용 처리한다(AUTH-13). */
    public Result signup(Command command) {
        if (!reviews.isConfigured()) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
        String email = command.email().toLowerCase(Locale.ROOT);
        return emailVerification.withVerifiedEmail(email, command.verificationToken(), () -> submit(email, command));
    }

    private Result submit(String email, Command command) {
        OperatorAccount account = accounts.findByEmail(email)
                .map(existing -> requireRetryable(existing, command.password()))
                .orElseGet(() -> createPending(email, command));
        UUID requestUuid = reviews.submit(new OwnerReviewGateway.Submission(account.getUuid(),
                command.registrationType(), command.registrationNumber(), command.businessName(),
                command.representativeName(), command.openingDate(), command.certificateMediaUuid()));
        return new Result(account.getUuid(), requestUuid, account.getStatus());
    }

    private OperatorAccount createPending(String email, Command command) {
        try {
            return accounts.saveAndFlush(OperatorAccount.pendingApproval(email, passwords.encode(command.password()),
                    command.name(), LocalDateTime.now(ZoneOffset.UTC)));
        } catch (DataIntegrityViolationException exception) {
            return accounts.findByEmail(email).map(account -> requireRetryable(account, command.password()))
                    .orElseThrow(() -> exception);
        }
    }

    private OperatorAccount requireRetryable(OperatorAccount account, String password) {
        if (account.getStatus() != OperatorAccount.Status.PENDING_APPROVAL
                || !passwords.matches(password, account.passwordHash().orElseThrow())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_USED);
        }
        return account;
    }

    public record Command(String email, String password, String name, UUID verificationToken,
                          String registrationType, String registrationNumber, String businessName,
                          String representativeName, LocalDate openingDate, UUID certificateMediaUuid) {
        @Override
        public String toString() {
            return "OwnerSignupCommand";
        }
    }

    public record Result(String operatorUuid, UUID approvalRequestUuid, OperatorAccount.Status status) {
    }
}
