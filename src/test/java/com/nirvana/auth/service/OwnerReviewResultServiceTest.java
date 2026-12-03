package com.nirvana.auth.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.OperatorAccount.Status;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import com.nirvana.auth.service.OwnerReviewResultService.Decision;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OwnerReviewResultServiceTest {
    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final ProcessedEventRepository events = mock(ProcessedEventRepository.class);
    private final OwnerReviewResultService service = new OwnerReviewResultService(accounts, events);
    private final UUID eventId = UUID.randomUUID();
    private final UUID operatorUuid = UUID.randomUUID();

    @Test
    void approvesPendingAccount() {
        when(events.markProcessed(eq(eventId.toString()), eq("BusinessApproved"), any())).thenReturn(1);
        service.apply(eventId, operatorUuid, Decision.APPROVED);
        verify(accounts).updateStatus(operatorUuid.toString(), Status.PENDING_APPROVAL, Status.ACTIVE);
    }

    @Test
    void deletesOnlyPendingAccountOnRejection() {
        when(events.markProcessed(eq(eventId.toString()), eq("BusinessRejected"), any())).thenReturn(1);
        service.apply(eventId, operatorUuid, Decision.REJECTED);
        verify(accounts).deleteByUuidAndStatus(operatorUuid.toString(), Status.PENDING_APPROVAL);
    }

    @Test
    void ignoresDuplicateEvent() {
        service.apply(eventId, operatorUuid, Decision.REJECTED);
        verifyNoInteractions(accounts);
    }
}
