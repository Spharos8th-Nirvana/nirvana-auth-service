package com.nirvana.auth.integration;

import com.nirvana.auth.service.UserAccountService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
class ProfileCreatedListener {
    private static final String EVENT_TYPE = "ProfileCreated";
    private static final int SUPPORTED_SCHEMA_VERSION = 1;

    private final ObjectMapper json;
    private final UserAccountService accounts;

    @KafkaListener(topics = "${auth.profile-completion.topic}", groupId = "${auth.profile-completion.group-id}")
    void receive(ConsumerRecord<String, String> record) {
        ProfileCreated event = read(record.value());
        if (event == null) {
            return;
        }
        if (event.requestEventId() == null || event.userUuid() == null
                || !event.userUuid().toString().equals(record.key())) {
            throw new InvalidKafkaEventException();
        }
        accounts.activateRegistration(event.eventId(), event.userUuid());
    }

    private ProfileCreated read(String value) {
        if (value == null) {
            throw new InvalidKafkaEventException();
        }
        try {
            JsonNode message = json.readTree(value);
            JsonNode eventType = message.path("eventType");
            if (!eventType.isString() || eventType.stringValue().isBlank()) {
                throw new InvalidKafkaEventException();
            }
            if (!EVENT_TYPE.equals(eventType.stringValue())) {
                return null;
            }
            // Pre-outbox flat messages can have no eventId. Keep accepting them during the migration.
            if (!message.has("payload") && !message.has("schemaVersion")) {
                return json.treeToValue(message, ProfileCreated.class);
            }

            JsonNode payload = message.path("payload");
            JsonNode version = message.path("schemaVersion");
            JsonNode eventId = message.path("eventId");
            if (!payload.isObject() || !version.isIntegralNumber()
                    || version.asLong() != SUPPORTED_SCHEMA_VERSION
                    || !eventId.isString() || eventId.stringValue().length() != 36) {
                throw new InvalidKafkaEventException();
            }
            Payload fields = json.treeToValue(payload, Payload.class);
            return new ProfileCreated(UUID.fromString(eventId.stringValue()), fields.userUuid(), fields.requestEventId());
        } catch (JacksonException | IllegalArgumentException exception) {
            throw new InvalidKafkaEventException();
        }
    }

    private record ProfileCreated(UUID eventId, UUID userUuid, UUID requestEventId) {
    }

    private record Payload(UUID userUuid, UUID requestEventId) {
    }
}