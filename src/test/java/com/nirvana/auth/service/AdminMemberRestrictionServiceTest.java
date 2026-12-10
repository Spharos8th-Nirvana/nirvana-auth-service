package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.dto.admin.AdminMemberRestrictionRequest.Action;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AdminMemberRestrictionServiceTest {

    private static final UUID MEMBER = UUID.fromString("8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b");

    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final SessionService sessions = mock(SessionService.class);
    private final AdminMemberRestrictionService service =
            new AdminMemberRestrictionService(accounts, sessions);

    @Test
    void suspendsActiveMemberAndRevokesSessions() {
        accountWithStatus(Status.ACTIVE);
        assertThat(service.changeRestriction(MEMBER, Action.SUSPEND)).isEqualTo(Status.SUSPENDED);
        verify(accounts).updateStatus(MEMBER.toString(), Status.ACTIVE, Status.SUSPENDED);
        verify(sessions).revokeAllSessions(MEMBER.toString());
    }

    @Test
    void releasesSuspendedMember() {
        accountWithStatus(Status.SUSPENDED);
        assertThat(service.changeRestriction(MEMBER, Action.RELEASE)).isEqualTo(Status.ACTIVE);
        verify(accounts).updateStatus(MEMBER.toString(), Status.SUSPENDED, Status.ACTIVE);
        verifyNoInteractions(sessions);
    }

    @Test
    void repeatedSuspensionLeavesExistingStateIntact() {
        accountWithStatus(Status.SUSPENDED);

        assertThat(service.changeRestriction(MEMBER, Action.SUSPEND)).isEqualTo(Status.SUSPENDED);
        verify(accounts, never()).updateStatus(MEMBER.toString(), Status.ACTIVE, Status.SUSPENDED);
        verifyNoInteractions(sessions);
    }

    @Test
    void doesNotReactivateWithdrawnAccount() {
        accountWithStatus(Status.WITHDRAWN);

        assertThatThrownBy(() -> service.changeRestriction(MEMBER, Action.RELEASE))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.MEMBER_RESTRICTION_STATUS_CONFLICT));
        verifyNoInteractions(sessions);
    }

    private void accountWithStatus(Status status) {
        var account = mock(UserAccount.class);
        when(account.getStatus()).thenReturn(status);
        when(accounts.findByUuidForUpdate(MEMBER.toString())).thenReturn(Optional.of(account));
    }
}
