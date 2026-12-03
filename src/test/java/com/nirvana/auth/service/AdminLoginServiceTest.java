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
import com.nirvana.auth.domain.Admin;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginResult;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.AdminRepository;
import com.nirvana.auth.repository.LoginAttemptRedisRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.BeanUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AdminLoginServiceTest {

    private static final String EMAIL = "admin@example.invalid";
    private static final String PASSWORD = "ExampleAdmin1234!";
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder(4);
    private static final String HASH = ENCODER.encode(PASSWORD);
    private static final TokenPair TOKENS = new TokenPair("access", "refresh", 900);

    private final AdminRepository admins = mock(AdminRepository.class);
    private final LoginAttemptRedisRepository attempts = mock(LoginAttemptRedisRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private AdminLoginService service;

    @BeforeEach
    void setUp() {
        service = new AdminLoginService(admins, new PasswordAuthenticator(attempts, ENCODER), sessions);
        when(sessions.start(anyString(), any())).thenReturn(TOKENS);
    }

    @ParameterizedTest
    @EnumSource(Admin.Role.class)
    void logsInActiveAdminOfAnyRoleWithAdminAccountType(Admin.Role role) {
        Admin admin = admin(Admin.Status.ACTIVE, role);
        when(admins.findByEmailAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.of(admin));

        LoginResult result = service.login(new LoginCommand("  " + EMAIL + " ", PASSWORD));

        assertThat(result.tokens()).isEqualTo(TOKENS);
        assertThat(result.accountUuid()).isEqualTo(admin.getUuid());
        assertThat(result.accountType()).isEqualTo(AccountType.ADMIN);
        assertThat(result.status()).isEqualTo("ACTIVE");
        verify(attempts).clearFailures(AccountType.ADMIN, EMAIL);
        verify(sessions).start(admin.getUuid(), AccountType.ADMIN);
    }

    @Test
    void wrongPasswordCountsFailureAsAdmin() {
        when(admins.findByEmailAndDeletedAtIsNull(EMAIL))
                .thenReturn(Optional.of(admin(Admin.Status.ACTIVE, Admin.Role.ADMIN)));

        expect(ErrorCode.INVALID_CREDENTIALS, "WrongPassword1!");
        verify(attempts).recordFailure(AccountType.ADMIN, EMAIL);
        verify(sessions, never()).start(anyString(), any());
    }

    /** 삭제된 관리자는 저장소 조회에서 빠지므로 없는 계정과 같은 실패가 된다. */
    @Test
    void unknownOrDeletedAdminIsIndistinguishableAndCounted() {
        when(admins.findByEmailAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.empty());

        expect(ErrorCode.INVALID_CREDENTIALS, PASSWORD);
        verify(attempts).recordFailure(AccountType.ADMIN, EMAIL);
        verify(sessions, never()).start(anyString(), any());
    }

    @ParameterizedTest
    @EnumSource(value = Admin.Status.class, names = {"INACTIVE", "SUSPENDED"})
    void blockedAdminIsRevealedOnlyWithCorrectPassword(Admin.Status status) {
        when(admins.findByEmailAndDeletedAtIsNull(EMAIL)).thenReturn(Optional.of(admin(status, Admin.Role.ADMIN)));

        expect(ErrorCode.INVALID_CREDENTIALS, "WrongPassword1!");
        expect(ErrorCode.ACCOUNT_SUSPENDED, PASSWORD);
        verify(sessions, never()).start(anyString(), any());
    }

    @Test
    void lockedAdminLoginIsRejectedBeforeCheckingPassword() {
        when(attempts.isLocked(AccountType.ADMIN, EMAIL)).thenReturn(true);

        expect(ErrorCode.LOGIN_LOCKED, PASSWORD);
        verify(admins, never()).findByEmailAndDeletedAtIsNull(anyString());
        verify(attempts, never()).recordFailure(any(), anyString());
    }

    private void expect(ErrorCode code, String password) {
        assertThatThrownBy(() -> service.login(new LoginCommand(EMAIL, password)))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
    }

    private static Admin admin(Admin.Status status, Admin.Role role) {
        Admin admin = BeanUtils.instantiateClass(Admin.class);
        ReflectionTestUtils.setField(admin, "uuid", UUID.randomUUID().toString());
        ReflectionTestUtils.setField(admin, "email", EMAIL);
        ReflectionTestUtils.setField(admin, "passwordHash", HASH);
        ReflectionTestUtils.setField(admin, "name", "관리자");
        ReflectionTestUtils.setField(admin, "role", role);
        ReflectionTestUtils.setField(admin, "status", status);
        return admin;
    }
}
