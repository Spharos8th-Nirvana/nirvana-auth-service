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
import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginResult;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import com.nirvana.auth.repository.OperatorAccountRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.BeanUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class OperatorLoginServiceTest {

    private static final String EMAIL = "operator@example.invalid";
    private static final String PASSWORD = "ExampleOperator1234!";
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder(4);
    private static final String HASH = ENCODER.encode(PASSWORD);
    private static final TokenPair TOKENS = new TokenPair("access", "refresh", 900);

    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final LoginAttemptRedisRepository attempts = mock(LoginAttemptRedisRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private OperatorLoginService service;

    @BeforeEach
    void setUp() {
        service = new OperatorLoginService(accounts, new PasswordAuthenticator(attempts, ENCODER), sessions);
        when(sessions.start(anyString(), any())).thenReturn(TOKENS);
    }

    @Test
    void logsInActiveOperatorWithOperatorAccountType() {
        OperatorAccount account = account(OperatorAccount.Status.ACTIVE);
        when(accounts.findByEmailForSession(EMAIL)).thenReturn(Optional.of(account));

        LoginResult result = service.login(new LoginCommand("  " + EMAIL + " ", PASSWORD));

        assertThat(result.tokens()).isEqualTo(TOKENS);
        assertThat(result.accountUuid()).isEqualTo(account.getUuid());
        assertThat(result.accountType()).isEqualTo(AccountType.OPERATOR);
        assertThat(result.status()).isEqualTo("ACTIVE");
        verify(attempts).clearFailures(AccountType.OPERATOR, EMAIL);
        verify(sessions).start(account.getUuid(), AccountType.OPERATOR);
    }

    @Test
    void wrongPasswordCountsFailureAsOperator() {
        when(accounts.findByEmailForSession(EMAIL)).thenReturn(Optional.of(account(OperatorAccount.Status.ACTIVE)));

        expect(ErrorCode.INVALID_CREDENTIALS, "WrongPassword1!");
        verify(attempts).recordFailure(AccountType.OPERATOR, EMAIL);
        verify(sessions, never()).start(anyString(), any());
    }

    @Test
    void unknownEmailIsIndistinguishableAndCounted() {
        when(accounts.findByEmailForSession(EMAIL)).thenReturn(Optional.empty());

        expect(ErrorCode.INVALID_CREDENTIALS, PASSWORD);
        verify(attempts).recordFailure(AccountType.OPERATOR, EMAIL);
    }

    @ParameterizedTest
    @EnumSource(value = OperatorAccount.Status.class, names = {"INACTIVE", "SUSPENDED"})
    void blockedOperatorIsRevealedOnlyWithCorrectPassword(OperatorAccount.Status status) {
        when(accounts.findByEmailForSession(EMAIL)).thenReturn(Optional.of(account(status)));

        expect(ErrorCode.INVALID_CREDENTIALS, "WrongPassword1!");
        expect(ErrorCode.ACCOUNT_SUSPENDED, PASSWORD);
        verify(sessions, never()).start(anyString(), any());
    }

    @Test
    void pendingApprovalOperatorIsRevealedOnlyWithCorrectPassword() {
        when(accounts.findByEmailForSession(EMAIL)).thenReturn(Optional.of(account(OperatorAccount.Status.PENDING_APPROVAL)));

        expect(ErrorCode.INVALID_CREDENTIALS, "WrongPassword1!");
        expect(ErrorCode.ACCOUNT_PENDING_APPROVAL, PASSWORD);
        verify(sessions, never()).start(anyString(), any());
    }

    @Test
    void lockedOperatorLoginIsRejectedBeforeCheckingPassword() {
        when(attempts.isLocked(AccountType.OPERATOR, EMAIL)).thenReturn(true);

        expect(ErrorCode.LOGIN_LOCKED, PASSWORD);
        verify(accounts, never()).findByEmailForSession(anyString());
        verify(attempts, never()).recordFailure(any(), anyString());
    }

    private void expect(ErrorCode code, String password) {
        assertThatThrownBy(() -> service.login(new LoginCommand(EMAIL, password)))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
    }

    private static OperatorAccount account(OperatorAccount.Status status) {
        OperatorAccount account = BeanUtils.instantiateClass(OperatorAccount.class);
        ReflectionTestUtils.setField(account, "uuid", UUID.randomUUID().toString());
        ReflectionTestUtils.setField(account, "email", EMAIL);
        ReflectionTestUtils.setField(account, "passwordHash", HASH);
        ReflectionTestUtils.setField(account, "status", status);
        return account;
    }
}
