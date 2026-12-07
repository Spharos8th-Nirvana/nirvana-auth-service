package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount.Status;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OwnerReviewResultService {
    private final OperatorAccountRepository accounts;
    private final ProcessedEventRepository processedEvents;

    @Transactional
    public void apply(UUID eventId, UUID operatorUuid, Decision decision) {
        if (processedEvents.markProcessed(eventId.toString(), decision.eventType(), LocalDateTime.now(ZoneOffset.UTC)) == 0) {
            return;
        }
        switch (decision) {
            case APPROVED -> accounts.updateStatus(operatorUuid.toString(), Status.PENDING_APPROVAL, Status.ACTIVE);
            case REJECTED -> accounts.deleteByUuidAndStatus(operatorUuid.toString(), Status.PENDING_APPROVAL);
        }
    }

    public enum Decision {
        APPROVED("BusinessApproved"),
        REJECTED("BusinessRejected");

        private final String eventType;

        Decision(String eventType) {
            this.eventType = eventType;
        }

        public String eventType() {
            return eventType;
        }
    }
}
