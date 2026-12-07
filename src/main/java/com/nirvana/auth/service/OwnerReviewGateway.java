package com.nirvana.auth.service;

import java.time.LocalDate;
import java.util.UUID;

public interface OwnerReviewGateway {
    boolean isConfigured();

    UUID submit(Submission submission);

    record Submission(String operatorUuid, String registrationType, String registrationNumber,
                      String businessName, String representativeName, LocalDate openingDate, UUID certificateMediaUuid) {
    }
}
