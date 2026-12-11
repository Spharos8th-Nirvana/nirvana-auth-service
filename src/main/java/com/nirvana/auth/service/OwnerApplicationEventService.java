package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.domain.OwnerApplication.Status;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.OwnerApplicationRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OwnerApplicationEventService {
    private final OwnerApplicationRepository applications;
    private final OperatorAccountRepository accounts;
    private final OwnerSignupEvents events;

    @Transactional
    public void documentRegistered(UUID applicationUuid, UUID operatorUuid, List<UUID> fileUuids) {
        applications.findByApplicationUuid(applicationUuid.toString())
                .filter(application -> application.getOperatorUuid().equals(operatorUuid.toString()))
                .filter(application -> application.getStatus() == Status.PENDING_DOCUMENT)
                .ifPresent(application -> {
                    application.documentRegistered(fileUuids);
                    events.enqueue(application.getApplicationUuid(), "OwnerReviewRequested",
                            new OwnerSignupEvents.ReviewRequest(application.getApplicationUuid(),
                                    application.getOperatorUuid(), application.getRegistrationType(),
                                    application.getRegistrationNumber(), application.getBusinessName(),
                                    application.getRepresentativeName(), application.getOpeningDate(),
                                    application.getFileUuids()));
                });
    }

    @Transactional
    public void apply(UUID applicationUuid, UUID operatorUuid, Outcome outcome, UUID reference, String reasonCode) {
        applications.findByApplicationUuid(applicationUuid.toString())
                .filter(application -> application.getOperatorUuid().equals(operatorUuid.toString()))
                .filter(application -> application.getStatus() == outcome.expected)
                .ifPresent(application -> {
                    switch (outcome) {
                        case REVIEW_SUBMITTED -> application.reviewSubmitted(reference);
                        case DOCUMENT_FAILED, REVIEW_SUBMISSION_FAILED -> {
                            application.fail(outcome.failure, reasonCode);
                            accounts.deleteByUuidAndStatus(application.getOperatorUuid(),
                                    OperatorAccount.Status.PENDING_APPROVAL);
                        }
                    }
                });
    }

    public enum Outcome {
        DOCUMENT_FAILED(Status.PENDING_DOCUMENT, Status.DOCUMENT_FAILED),
        REVIEW_SUBMITTED(Status.PENDING_REVIEW_SUBMISSION, null),
        REVIEW_SUBMISSION_FAILED(Status.PENDING_REVIEW_SUBMISSION, Status.REVIEW_SUBMISSION_FAILED);

        private final Status expected;
        private final Status failure;

        Outcome(Status expected, Status failure) {
            this.expected = expected;
            this.failure = failure;
        }
    }
}
