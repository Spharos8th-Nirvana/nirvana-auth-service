package com.nirvana.auth.integration;

import com.nirvana.auth.service.OwnerReviewResultService;
import com.nirvana.auth.service.OwnerReviewResultService.Decision;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "auth.owner-review.events-enabled", havingValue = "true")
class OwnerReviewResultListener {
    private final ObjectMapper json;
    private final OwnerReviewResultService results;

    @KafkaListener(topics = "${auth.owner-review.result-topic}", groupId = "${auth.owner-review.result-group-id}")
    void receive(ConsumerRecord<String, String> record) {
        JsonNode event = read(record.value());
        JsonNode type = event.path("eventType");
        if (!type.isString() || type.stringValue().isBlank()) {
            throw new InvalidKafkaEventException();
        }
        for (Decision decision : Decision.values()) {
            if (decision.eventType().equals(type.stringValue())) {
                apply(record.key(), event, decision);
                return;
            }
        }
    }

    private JsonNode read(String value) {
        if (value == null) {
            throw new InvalidKafkaEventException();
        }
        try {
            return json.readTree(value);
        } catch (JacksonException exception) {
            throw new InvalidKafkaEventException();
        }
    }

    private void apply(String key, JsonNode event, Decision decision) {
        JsonNode version = event.path("schemaVersion");
        if (!version.isIntegralNumber() || version.asLong() != 1) {
            throw new InvalidKafkaEventException();
        }
        UUID eventId = readUuid(event.path("eventId"));
        JsonNode payload = event.path("payload");
        UUID operatorUuid = readUuid(payload.path("operatorUuid"));
        if (!operatorUuid.toString().equals(key)) {
            throw new InvalidKafkaEventException();
        }
        JsonNode reason = payload.path("rejectReason");
        if (!reason.isMissingNode() && !reason.isNull() && !reason.isString()) {
            throw new InvalidKafkaEventException();
        }
        results.apply(eventId, operatorUuid, decision, reason.isString() ? reason.stringValue() : null);
    }

    private static UUID readUuid(JsonNode node) {
        if (!node.isString() || node.stringValue().length() != 36) {
            throw new InvalidKafkaEventException();
        }
        try {
            return UUID.fromString(node.stringValue());
        } catch (IllegalArgumentException exception) {
            throw new InvalidKafkaEventException();
        }
    }
}