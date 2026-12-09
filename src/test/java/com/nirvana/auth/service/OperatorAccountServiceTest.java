package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.operator.MyOperatorAccountResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class OperatorAccountServiceTest {
    private static final String UUID = "8c1f2a3b-4d5e-4f60-9a7b-8c9d0e1f2a3b";
    private static final String SID = "3f0c2b9e-1d4a-4c6b-8e7f-5a2b1c0d9e8f";
    private static final String CURRENT = "Current1!";
    private static final String NEXT = "NewPass1!";

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private final OperatorAccountService service = new OperatorAccountService(accounts, encoder, sessions);

    private OperatorAccount account;

    @BeforeEach
    void setUp() {
        account = OperatorAccount.staff(UUID, "staff@example.com", encoder.encode(CURRENT), "김직원");
        when(accounts.findByUuid(UUID)).thenReturn(Optional.of(account));
        when(accounts.findByUuidForUpdate(UUID)).thenReturn(Optional.of(account));
    }

    @Test
    void returnsOwnAccount() {
        assertThat(service.getMyAccount(UUID))
                .isEqualTo(new MyOperatorAccountResponse(UUID, "staff@example.com", "김직원", "ACTIVE"));
    }

    @Test
    void rejectsMissingAccountOnLookup() {
        when(accounts.findByUuid("missing")).thenReturn(Optional.empty());

        assertError(() -> service.getMyAccount("missing"), ErrorCode.UNAUTHORIZED);
    }

    @Test
    void changesNameWithoutSurroundingSpaces() {
        assertThat(service.changeName(UUID, "  이운영  ")).isEqualTo("이운영");

        assertThat(account.getName()).isEqualTo("이운영");
    }

    @Test
    void rejectsMissingAccountOnNameChange() {
        when(accounts.findByUuidForUpdate("missing")).thenReturn(Optional.empty());

        assertError(() -> service.changeName("missing", "이운영"), ErrorCode.UNAUTHORIZED);
    }

    @Test
    void changesPasswordAndRevokesOtherSessions() {
        service.changePassword(UUID, SID, CURRENT, NEXT);

        verify(sessions).revokeOtherSessions(UUID, SID);
        assertThat(encoder.matches(NEXT, account.passwordHash().orElseThrow())).isTrue();
        assertThat(encoder.matches(CURRENT, account.passwordHash().orElseThrow())).isFalse();
    }

    @Test
    void rejectsWrongCurrentPasswordWithoutTouchingSessions() {
        assertError(() -> service.changePassword(UUID, SID, "Wrong1!!", NEXT), ErrorCode.PASSWORD_MISMATCH);

        verify(sessions, never()).revokeOtherSessions(anyString(), anyString());
        assertThat(encoder.matches(CURRENT, account.passwordHash().orElseThrow())).isTrue();
    }

    @Test
    void rejectsMissingAccountOnPasswordChange() {
        when(accounts.findByUuidForUpdate("missing")).thenReturn(Optional.empty());

        assertError(() -> service.changePassword("missing", SID, CURRENT, NEXT), ErrorCode.UNAUTHORIZED);
        verify(sessions, never()).revokeOtherSessions(anyString(), anyString());
    }

    @Test
    void keepsOldPasswordWhenSessionsCannotBeRevoked() {
        when(sessions.revokeOtherSessions(UUID, SID)).thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        assertError(() -> service.changePassword(UUID, SID, CURRENT, NEXT), ErrorCode.UNAUTHORIZED);
        assertThat(encoder.matches(CURRENT, account.passwordHash().orElseThrow())).isTrue();
    }

    private static void assertError(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
    }
}
