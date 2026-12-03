package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class PasswordChangeServiceTest {
    private static final String SID = "3f0c2b9e-1d4a-4c6b-8e7f-5a2b1c0d9e8f";
    private static final String CURRENT = "Current1!";
    private static final String NEXT = "NewPass1!";

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private final PasswordChangeService service = new PasswordChangeService(accounts, encoder, sessions);

    private UserAccount account;

    @BeforeEach
    void setUp() {
        account = UserAccount.generalBuilder().email("user@example.com").passwordHash(encoder.encode(CURRENT))
                .phone("01012345678").requiredTermsAgreedAt(LocalDateTime.now()).build();
        when(accounts.findByUuidForUpdate(account.getUuid())).thenReturn(Optional.of(account));
    }

    @Test
    void changesPasswordAndRevokesOtherSessions() {
        service.change(account.getUuid(), SID, CURRENT, NEXT);

        verify(sessions).revokeOtherSessions(account.getUuid(), SID);
        assertThat(encoder.matches(NEXT, account.passwordHash().orElseThrow())).isTrue();
        assertThat(encoder.matches(CURRENT, account.passwordHash().orElseThrow())).isFalse();
    }

    @Test
    void rejectsWrongCurrentPasswordWithoutTouchingSessions() {
        assertError(() -> service.change(account.getUuid(), SID, "Wrong1!!", NEXT), ErrorCode.PASSWORD_MISMATCH);

        verify(sessions, never()).revokeOtherSessions(anyString(), anyString());
        assertThat(encoder.matches(CURRENT, account.passwordHash().orElseThrow())).isTrue();
    }

    @Test
    void rejectsSocialOnlyAccount() {
        ReflectionTestUtils.setField(account, "passwordHash", null);

        assertError(() -> service.change(account.getUuid(), SID, CURRENT, NEXT), ErrorCode.FORBIDDEN);
        verify(sessions, never()).revokeOtherSessions(anyString(), anyString());
    }

    @Test
    void rejectsMissingOrWithdrawnAccount() {
        when(accounts.findByUuidForUpdate("missing")).thenReturn(Optional.empty());
        assertError(() -> service.change("missing", SID, CURRENT, NEXT), ErrorCode.UNAUTHORIZED);

        ReflectionTestUtils.setField(account, "status", UserAccount.Status.WITHDRAWN);
        assertError(() -> service.change(account.getUuid(), SID, CURRENT, NEXT), ErrorCode.UNAUTHORIZED);
        verify(sessions, never()).revokeOtherSessions(anyString(), anyString());
    }

    @Test
    void keepsOldPasswordWhenSessionsCannotBeRevoked() {
        when(sessions.revokeOtherSessions(account.getUuid(), SID))
                .thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        assertError(() -> service.change(account.getUuid(), SID, CURRENT, NEXT), ErrorCode.UNAUTHORIZED);
        assertThat(encoder.matches(CURRENT, account.passwordHash().orElseThrow())).isTrue();
    }

    private static void assertError(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
    }
}
