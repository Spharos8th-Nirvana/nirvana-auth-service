package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.password.ResetPasswordCommand;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import com.nirvana.auth.repository.UserAccountRepository;

class PasswordResetServiceTest {
    private static final String EMAIL = "member@example.com";
    private static final String NEW_PASSWORD = "NewPassw0rd!";
    private static final UUID TOKEN = UUID.fromString("0b7e2f4a-3c1d-4e5f-8a9b-1c2d3e4f5a6b");

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final PasswordResetEmailVerificationService verification = mock(PasswordResetEmailVerificationService.class);
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private final LoginAttemptRedisRepository loginAttempts = mock(LoginAttemptRedisRepository.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final PasswordResetService service = new PasswordResetService(verification, accounts, encoder, sessions,
            loginAttempts, transactionManager);

    @BeforeEach
    void runActionWithVerifiedToken() {
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        when(verification.withVerifiedEmail(eq(EMAIL), eq(TOKEN), any()))
                .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(2).get());
    }

    @Test
    void mailsCodeToAccountWithPassword() {
        when(accounts.findByEmailActive(EMAIL)).thenReturn(Optional.of(account(UserAccount.Status.ACTIVE, "old-hash")));

        service.sendCode(" " + EMAIL + " ");

        verify(verification).sendCode(EMAIL);
        verify(verification, never()).recordSendWithoutMail(anyString());
    }

    @Test
    void mailsCodeToSuspendedAccount() {
        when(accounts.findByEmailActive(EMAIL)).thenReturn(Optional.of(account(UserAccount.Status.SUSPENDED, "old-hash")));

        service.sendCode(EMAIL);

        verify(verification).sendCode(EMAIL);
    }

    @Test
    void recordsSendWithoutMailForMissingSocialOnlyOrWithdrawnAccount() {
        when(accounts.findByEmailActive("missing@example.com")).thenReturn(Optional.empty());
        when(accounts.findByEmailActive("social@example.com"))
                .thenReturn(Optional.of(account(UserAccount.Status.ACTIVE, null)));
        when(accounts.findByEmailActive("withdrawn@example.com"))
                .thenReturn(Optional.of(account(UserAccount.Status.WITHDRAWN, "old-hash")));

        service.sendCode("missing@example.com");
        service.sendCode("social@example.com");
        service.sendCode("withdrawn@example.com");

        verify(verification).recordSendWithoutMail("missing@example.com");
        verify(verification).recordSendWithoutMail("social@example.com");
        verify(verification).recordSendWithoutMail("withdrawn@example.com");
        verify(verification, never()).sendCode(anyString());
    }

    @Test
    void revokesAllSessionsBeforeSavingNewPasswordAndClearsLoginLock() {
        UserAccount account = account(UserAccount.Status.ACTIVE, "old-hash");
        when(accounts.findByEmailActiveForUpdate(EMAIL)).thenReturn(Optional.of(account));
        AtomicReference<String> hashWhenRevoked = new AtomicReference<>();
        when(sessions.revokeAllSessions(account.getUuid())).thenAnswer(invocation -> {
            hashWhenRevoked.set(account.passwordHash().orElseThrow());
            return 2L;
        });

        service.reset(new ResetPasswordCommand(EMAIL, TOKEN, NEW_PASSWORD));

        assertThat(hashWhenRevoked.get()).isEqualTo("old-hash");
        assertThat(encoder.matches(NEW_PASSWORD, account.passwordHash().orElseThrow())).isTrue();
        verify(loginAttempts).unlock(AccountType.USER, EMAIL);
    }

    @Test
    void keepsPasswordWhenSessionsCannotBeRevoked() {
        UserAccount account = account(UserAccount.Status.ACTIVE, "old-hash");
        when(accounts.findByEmailActiveForUpdate(EMAIL)).thenReturn(Optional.of(account));
        when(sessions.revokeAllSessions(account.getUuid())).thenThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE));

        expect(ErrorCode.SERVICE_UNAVAILABLE, () -> service.reset(new ResetPasswordCommand(EMAIL, TOKEN, NEW_PASSWORD)));

        assertThat(account.passwordHash()).contains("old-hash");
        verify(loginAttempts, never()).unlock(any(), anyString());
    }

    @Test
    void rejectsTokenWhenAccountCannotBeReset() {
        when(accounts.findByEmailActiveForUpdate(EMAIL)).thenReturn(Optional.of(account(UserAccount.Status.ACTIVE, null)));

        expect(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN,
                () -> service.reset(new ResetPasswordCommand(EMAIL, TOKEN, NEW_PASSWORD)));

        when(accounts.findByEmailActiveForUpdate(EMAIL)).thenReturn(Optional.empty());
        expect(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN,
                () -> service.reset(new ResetPasswordCommand(EMAIL, TOKEN, NEW_PASSWORD)));
        verify(sessions, never()).revokeAllSessions(anyString());
    }

    @Test
    void propagatesInvalidToken() {
        when(verification.withVerifiedEmail(eq(EMAIL), eq(TOKEN), any()))
                .thenThrow(new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));

        expect(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN,
                () -> service.reset(new ResetPasswordCommand(EMAIL, TOKEN, NEW_PASSWORD)));
        verify(accounts, never()).findByEmailActiveForUpdate(anyString());
    }

    @Test
    void succeedsEvenIfLoginLockCannotBeCleared() {
        UserAccount account = account(UserAccount.Status.ACTIVE, "old-hash");
        when(accounts.findByEmailActiveForUpdate(EMAIL)).thenReturn(Optional.of(account));
        doThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE)).when(loginAttempts).unlock(AccountType.USER, EMAIL);

        service.reset(new ResetPasswordCommand(EMAIL, TOKEN, NEW_PASSWORD));

        assertThat(encoder.matches(NEW_PASSWORD, account.passwordHash().orElseThrow())).isTrue();
    }

    private static UserAccount account(UserAccount.Status status, String passwordHash) {
        UserAccount account = UserAccount.generalBuilder()
                .email(EMAIL)
                .passwordHash("old-hash")
                .phone("01012345678")
                .requiredTermsAgreedAt(LocalDateTime.of(2026, 11, 30, 1, 2, 3))
                .build();
        ReflectionTestUtils.setField(account, "status", status);
        ReflectionTestUtils.setField(account, "passwordHash", passwordHash);
        return account;
    }

    private static void expect(ErrorCode errorCode, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(errorCode));
    }
}
