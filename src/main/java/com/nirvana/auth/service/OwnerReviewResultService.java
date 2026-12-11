package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount.Status;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.OwnerApplicationRepository;
import com.nirvana.auth.domain.OwnerApplication;
import com.nirvana.auth.repository.ProcessedEventRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OwnerReviewResultService {
    private final OperatorAccountRepository accounts;
    private final OwnerApplicationRepository applications;
    private final ProcessedEventRepository processedEvents;
    private final ApplicationEventPublisher publisher;

    @Transactional
    public void apply(UUID eventId, UUID operatorUuid, Decision decision, String rejectReason) {
        if (processedEvents.markProcessed(eventId.toString(), decision.eventType(), LocalDateTime.now(ZoneOffset.UTC)) == 0) {
            return;
        }
        var application = applications.findByOperatorUuid(operatorUuid.toString());
        if (application.isPresent()) {
            OwnerApplication ownerApplication = application.get();
            if (ownerApplication.getStatus() != OwnerApplication.Status.PENDING_REVIEW
                    && ownerApplication.getStatus() != OwnerApplication.Status.PENDING_REVIEW_SUBMISSION) {
                return;
            }
            ownerApplication.decide(decision == Decision.APPROVED);
        }
        switch (decision) {
            case APPROVED -> accounts.updateStatus(operatorUuid.toString(), Status.PENDING_APPROVAL, Status.ACTIVE);
            case REJECTED -> reject(eventId, operatorUuid.toString(), rejectReason);
        }
    }

    private void reject(UUID eventId, String operatorUuid, String reason) {
        accounts.findByUuidForUpdate(operatorUuid)
                .filter(account -> account.getStatus() == Status.PENDING_APPROVAL)
                .ifPresent(account -> {
                    String email = account.getEmail();
                    if (accounts.deleteByUuidAndStatus(operatorUuid, Status.PENDING_APPROVAL) == 1) {
                        publisher.publishEvent(new OwnerReviewRejected(eventId, email, reason));
                    }
                });
    }

    record OwnerReviewRejected(UUID eventId, String email, String reason) {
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
