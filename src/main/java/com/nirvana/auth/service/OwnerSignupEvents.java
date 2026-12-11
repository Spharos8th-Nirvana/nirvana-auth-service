package com.nirvana.auth.service;

import com.nirvana.auth.domain.OutboxEvent;
import com.nirvana.auth.dto.event.EventEnvelope;
import com.nirvana.auth.dto.signup.OwnerSignupDocument;
import com.nirvana.auth.repository.OutboxEventRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class OwnerSignupEvents {
    private final OutboxEventRepository outbox;
    private final ObjectMapper json;

    void enqueue(String applicationUuid, String type, Object payload) {
        var now = LocalDateTime.now(ZoneOffset.UTC);
        var event = EventEnvelope.of(type, 1, now.toInstant(ZoneOffset.UTC), payload);
        outbox.save(new OutboxEvent(event.eventId(), "OWNER_APPLICATION", applicationUuid, type,
                json.writeValueAsString(event), now));
    }

    record DocumentRequest(String applicationUuid, String operatorUuid,
                           List<OwnerSignupDocument> documents) {
    }

    record ReviewRequest(String applicationUuid, String operatorUuid, String registrationType,
                         String registrationNumber, String businessName, String representativeName,
                         LocalDate openingDate, List<UUID> fileUuids) {
    }
}
