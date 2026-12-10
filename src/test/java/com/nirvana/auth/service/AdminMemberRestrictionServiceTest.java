package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.dto.admin.AdminMemberRestrictionRequest;
import com.nirvana.auth.dto.admin.AdminMemberRestrictionRequest.Action;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.MemberRestrictionHistoryRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AdminMemberRestrictionServiceTest {

    private static final UUID MEMBER = UUID.fromString("8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b");
    private static final UUID ADMIN = UUID.fromString("5d6acd75-b9bd-4dbc-850a-247fc5c0b549");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-10T04:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 4, 0);

    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final MemberRestrictionHistoryRepository history = mock(MemberRestrictionHistoryRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private final AdminMemberRestrictionService service =
            new AdminMemberRestrictionService(accounts, history, sessions, CLOCK);

    @Test
    void suspendsActiveMemberAndRevokesSessions() {
        accountWithStatus(Status.ACTIVE);
        var request = new AdminMemberRestrictionRequest(Action.SUSPEND, "스팸", "반복 게시");

        assertThat(service.changeRestriction(MEMBER, ADMIN, request)).isEqualTo(Status.SUSPENDED);
        verify(accounts).updateStatus(MEMBER.toString(), Status.ACTIVE, Status.SUSPENDED);
        verify(history).record(MEMBER, ADMIN, Status.ACTIVE, Status.SUSPENDED, request, NOW);
        verify(sessions).revokeAllSessions(MEMBER.toString());
    }

    @Test
    void releasesSuspendedMemberAndRecordsHistory() {
        accountWithStatus(Status.SUSPENDED);
        var request = new AdminMemberRestrictionRequest(Action.RELEASE, null, "재검토 완료");

        assertThat(service.changeRestriction(MEMBER, ADMIN, request)).isEqualTo(Status.ACTIVE);
        verify(accounts).updateStatus(MEMBER.toString(), Status.SUSPENDED, Status.ACTIVE);
        verify(history).record(MEMBER, ADMIN, Status.SUSPENDED, Status.ACTIVE, request, NOW);
        verifyNoInteractions(sessions);
    }

    @Test
    void repeatedSuspensionDoesNotDuplicateHistory() {
        accountWithStatus(Status.SUSPENDED);

        assertThat(service.changeRestriction(MEMBER, ADMIN,
                new AdminMemberRestrictionRequest(Action.SUSPEND, "스팸", null))).isEqualTo(Status.SUSPENDED);
        verifyNoInteractions(history, sessions);
    }

    @Test
    void doesNotReactivateWithdrawnAccount() {
        accountWithStatus(Status.WITHDRAWN);

        assertThatThrownBy(() -> service.changeRestriction(MEMBER, ADMIN,
                new AdminMemberRestrictionRequest(Action.RELEASE, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.MEMBER_RESTRICTION_STATUS_CONFLICT));
        verifyNoInteractions(history, sessions);
    }

    private void accountWithStatus(Status status) {
        var account = mock(UserAccount.class);
        when(account.getStatus()).thenReturn(status);
        when(accounts.findByUuidForUpdate(MEMBER.toString())).thenReturn(Optional.of(account));
    }
}
