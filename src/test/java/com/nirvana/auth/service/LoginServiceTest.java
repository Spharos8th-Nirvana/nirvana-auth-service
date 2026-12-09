package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginResult;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import com.nirvana.auth.repository.SocialAccountRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class LoginServiceTest {

    private static final String EMAIL = "member@example.invalid";
    private static final String PASSWORD = "ExampleSignup1234!";
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder(4);
    private static final String HASH = ENCODER.encode(PASSWORD);
    private static final TokenPair TOKENS = new TokenPair("access", "refresh", 900);

    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final LoginAttemptRedisRepository attempts = mock(LoginAttemptRedisRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private LoginService service;

    @BeforeEach
    void setUp() {
        service = new LoginService(accounts, new PasswordAuthenticator(attempts, ENCODER), sessions, mock(SocialAccountRepository.class));
        when(sessions.start(anyString(), any())).thenReturn(TOKENS);
    }

    @ParameterizedTest
    @EnumSource(value = UserAccount.Status.class, names = {"ACTIVE", "PENDING_REGISTRATION", "WITHDRAWN_PENDING"})
    void logsInAllowedAccountsAndClearsFailures(UserAccount.Status status) {
        UserAccount account = account(status, HASH);
        when(accounts.findByEmailActiveForSession(EMAIL)).thenReturn(Optional.of(account));

        LoginResult result = service.login(new LoginCommand("  " + EMAIL + " ", PASSWORD));

        assertThat(result.tokens()).isEqualTo(TOKENS);
        assertThat(result.accountUuid()).isEqualTo(account.getUuid());
        assertThat(result.accountType()).isEqualTo(AccountType.USER);
        assertThat(result.status()).isEqualTo(status.name());
        verify(attempts).clearFailures(AccountType.USER, EMAIL);
        verify(sessions).start(account.getUuid(), AccountType.USER);
    }

    @Test
    void wrongPasswordCountsFailure() {
        when(accounts.findByEmailActiveForSession(EMAIL)).thenReturn(Optional.of(account(UserAccount.Status.ACTIVE, HASH)));

        expect(ErrorCode.INVALID_CREDENTIALS, "WrongPassword1!");
        verify(attempts).recordFailure(AccountType.USER, EMAIL);
        verify(sessions, never()).start(anyString(), any());
    }

    @Test
    void unknownEmailIsIndistinguishableAndCounted() {
        when(accounts.findByEmailActiveForSession(EMAIL)).thenReturn(Optional.empty());

        expect(ErrorCode.INVALID_CREDENTIALS, PASSWORD);
        verify(attempts).recordFailure(AccountType.USER, EMAIL);
    }

    @Test
    void socialOnlyAndWithdrawnAccountsCannotUsePassword() {
        when(accounts.findByEmailActiveForSession(EMAIL)).thenReturn(Optional.of(account(UserAccount.Status.ACTIVE, null)));
        expect(ErrorCode.INVALID_CREDENTIALS, PASSWORD);

        when(accounts.findByEmailActiveForSession(EMAIL)).thenReturn(Optional.of(account(UserAccount.Status.WITHDRAWN, HASH)));
        expect(ErrorCode.INVALID_CREDENTIALS, PASSWORD);
    }

    @Test
    void passwordBeyondBcryptLimitNeverMatches() {
        String longPassword = PASSWORD + "x".repeat(80);
        when(accounts.findByEmailActiveForSession(EMAIL))
                .thenReturn(Optional.of(account(UserAccount.Status.ACTIVE, ENCODER.encode(longPassword.substring(0, 72)))));

        expect(ErrorCode.INVALID_CREDENTIALS, longPassword);
    }

    @ParameterizedTest
    @EnumSource(value = UserAccount.Status.class, names = {"INACTIVE", "SUSPENDED"})
    void blockedAccountIsRevealedOnlyWithCorrectPassword(UserAccount.Status status) {
        when(accounts.findByEmailActiveForSession(EMAIL)).thenReturn(Optional.of(account(status, HASH)));

        expect(ErrorCode.INVALID_CREDENTIALS, "WrongPassword1!");
        expect(ErrorCode.ACCOUNT_SUSPENDED, PASSWORD);
        verify(attempts).clearFailures(AccountType.USER, EMAIL);
        verify(sessions, never()).start(anyString(), any());
    }

    @Test
    void lockedLoginIsRejectedBeforeCheckingPassword() {
        when(attempts.isLocked(AccountType.USER, EMAIL)).thenReturn(true);

        expect(ErrorCode.LOGIN_LOCKED, PASSWORD);
        verify(accounts, never()).findByEmailActiveForSession(anyString());
        verify(attempts, never()).recordFailure(any(), anyString());
    }

    private void expect(ErrorCode code, String password) {
        assertThatThrownBy(() -> service.login(new LoginCommand(EMAIL, password)))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
    }

    private static UserAccount account(UserAccount.Status status, String passwordHash) {
        UserAccount account = UserAccount.generalBuilder()
                .email(EMAIL)
                .passwordHash("placeholder")
                .phone("01000000000")
                .requiredTermsAgreedAt(LocalDateTime.now())
                .build();
        ReflectionTestUtils.setField(account, "passwordHash", passwordHash);
        ReflectionTestUtils.setField(account, "status", status);
        return account;
    }
}
