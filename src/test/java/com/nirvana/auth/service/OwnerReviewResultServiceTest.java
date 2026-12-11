package com.nirvana.auth.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.domain.OperatorAccount.Status;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import com.nirvana.auth.service.OwnerReviewResultService.Decision;
import com.nirvana.auth.service.OwnerReviewResultService.OwnerReviewRejected;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class OwnerReviewResultServiceTest {
    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final ProcessedEventRepository events = mock(ProcessedEventRepository.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final OwnerReviewResultService service = new OwnerReviewResultService(accounts, mock(com.nirvana.auth.repository.OwnerApplicationRepository.class), events, publisher);
    private final UUID eventId = UUID.randomUUID();
    private final UUID operatorUuid = UUID.randomUUID();

    @Test
    void approvesPendingAccount() {
        when(events.markProcessed(eq(eventId.toString()), eq("BusinessApproved"), any())).thenReturn(1);
        service.apply(eventId, operatorUuid, Decision.APPROVED, null);
        verify(accounts).updateStatus(operatorUuid.toString(), Status.PENDING_APPROVAL, Status.ACTIVE);
        verifyNoInteractions(publisher);
    }

    @Test
    void publishesRejectionForDeletedPendingAccount() {
        var account = mock(OperatorAccount.class);
        when(account.getEmail()).thenReturn("operator@example.invalid");
        when(account.getStatus()).thenReturn(Status.PENDING_APPROVAL);
        when(accounts.findByUuidForUpdate(operatorUuid.toString())).thenReturn(Optional.of(account));
        when(accounts.deleteByUuidAndStatus(operatorUuid.toString(), Status.PENDING_APPROVAL)).thenReturn(1);
        when(events.markProcessed(eq(eventId.toString()), eq("BusinessRejected"), any())).thenReturn(1);

        service.apply(eventId, operatorUuid, Decision.REJECTED, "서류 확인 필요");

        verify(publisher).publishEvent(new OwnerReviewRejected(eventId, "operator@example.invalid", "서류 확인 필요"));
    }

    @Test
    void ignoresRejectionForActiveAccount() {
        var account = mock(OperatorAccount.class);
        when(account.getStatus()).thenReturn(Status.ACTIVE);
        when(accounts.findByUuidForUpdate(operatorUuid.toString())).thenReturn(Optional.of(account));
        when(events.markProcessed(eq(eventId.toString()), eq("BusinessRejected"), any())).thenReturn(1);

        service.apply(eventId, operatorUuid, Decision.REJECTED, null);

        verifyNoInteractions(publisher);
    }

    @Test
    void ignoresDuplicateEvent() {
        service.apply(eventId, operatorUuid, Decision.REJECTED, null);
        verifyNoInteractions(accounts, publisher);
    }
}