package com.nirvana.auth.service;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.password.ResetPasswordCommand;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 일반 회원 비밀번호 재설정 (AUTH-88). 가입 이메일로 받은 인증번호를 확인해 resetToken을 받고 새 비밀번호로 바꾼다.
 * 계정이 있는지 드러내지 않도록 발송 응답과 재발송 제한은 계정 유무와 관계없이 같다.
 */
@Slf4j
@Service
public class PasswordResetService {
    private final PasswordResetEmailVerificationService verification;
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final LoginAttemptRedisRepository loginAttempts;
    private final TransactionTemplate transaction;

    public PasswordResetService(PasswordResetEmailVerificationService verification, UserAccountRepository accounts,
            PasswordEncoder passwordEncoder, SessionService sessions, LoginAttemptRedisRepository loginAttempts,
            PlatformTransactionManager transactionManager) {
        this.verification = verification;
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.loginAttempts = loginAttempts;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setTimeout(10);
    }

    /**
     * 비밀번호가 있고 탈퇴 완료가 아닌 계정에만 인증번호 메일을 보낸다. 그 밖의 경우(계정 없음·소셜 전용·탈퇴 완료)에는
     * 메일 없이 같은 Redis 상태만 남겨 응답과 재발송 제한을 똑같이 맞춘다.
     *
     * @throws BusinessException 1분 안에 다시 요청하면 EMAIL_RESEND_TOO_SOON, 메일 발송 실패면 EMAIL_DELIVERY_FAILED
     */
    public void sendCode(String email) {
        String normalized = email.strip();
        boolean resettable = accounts.findByEmailActive(normalized).filter(PasswordResetService::isResettable).isPresent();
        if (resettable) {
            verification.sendCode(normalized);
        } else {
            verification.recordSendWithoutMail(normalized);
        }
    }

    /** @throws BusinessException 인증번호가 틀렸거나 만료·5회 실패면 INVALID_EMAIL_VERIFICATION_CODE */
    public UUID verifyCode(String email, String code) {
        return verification.verifyCode(email.strip(), code);
    }

    /**
     * resetToken을 한 번 쓰고 비밀번호를 바꾼다. 그 계정의 모든 세션을 먼저 끊고 비밀번호를 저장하므로, 세션을 끊지 못하면(Redis 장애)
     * 비밀번호도 바뀌지 않고 resetToken도 다시 쓸 수 있다. 성공하면 로그인 실패 잠금도 지운다.
     *
     * @throws BusinessException resetToken이 만료·사용됨·이메일 불일치이거나 재설정할 수 없는 계정이면 INVALID_EMAIL_VERIFICATION_TOKEN,
     *                           Redis 장애면 SERVICE_UNAVAILABLE
     */
    public void reset(ResetPasswordCommand command) {
        String email = command.email().strip();
        String newHash = passwordEncoder.encode(command.newPassword());
        UserAccount account = verification.withVerifiedEmail(email, command.resetToken(),
                () -> transaction.execute(status -> changePassword(email, newHash)));
        clearLoginLock(account);
    }

    private UserAccount changePassword(String email, String newHash) {
        UserAccount account = accounts.findByEmailActiveForUpdate(email)
                .filter(PasswordResetService::isResettable)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));
        long revoked = sessions.revokeAllSessions(account.getUuid());
        account.changePasswordHash(newHash);
        log.info("Password reset. userUuid={} revokedSessions={}", account.getUuid(), revoked);
        return account;
    }

    private void clearLoginLock(UserAccount account) {
        try {
            loginAttempts.unlock(AccountType.USER, account.getEmail());
        } catch (BusinessException exception) {
            log.warn("Could not clear login lock after password reset. userUuid={}", account.getUuid());
        }
    }

    private static boolean isResettable(UserAccount account) {
        return account.getStatus() != UserAccount.Status.WITHDRAWN && account.passwordHash().isPresent();
    }
}
