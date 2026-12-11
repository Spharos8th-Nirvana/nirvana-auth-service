package com.nirvana.auth.integration;

import com.nirvana.auth.dto.signup.OwnerSignupDocument;
import com.nirvana.auth.service.OwnerApplicationEventService;
import com.nirvana.auth.service.OwnerApplicationEventService.Outcome;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
class OwnerApplicationListener {
    private final ObjectMapper json;
    private final OwnerApplicationEventService applications;

    @KafkaListener(topics = "${auth.owner-signup.document-result-topic}", groupId = "${auth.owner-signup.result-group-id}")
    void documentResult(ConsumerRecord<String, String> record) {
        JsonNode event = read(record.value());
        JsonNode payload = event.path("payload");
        switch (event.path("eventType").asString("")) {
            case "OperatorDocumentRegistered" -> applications.documentRegistered(
                    applicationUuid(record, payload), readUuid(payload.path("operatorUuid")), fileUuids(payload));
            case "OperatorDocumentRegistrationFailed" -> {
                String reason = readReason(payload);
                if (!reason.equals("INVALID_DOCUMENT") && !reason.equals("MEDIA_ALREADY_EXISTS")) {
                    throw new InvalidKafkaEventException();
                }
                apply(record, payload, Outcome.DOCUMENT_FAILED, null, reason);
            }
            default -> throw new InvalidKafkaEventException();
        }
    }

    @KafkaListener(topics = "${auth.owner-signup.review-result-topic}", groupId = "${auth.owner-signup.result-group-id}")
    void reviewResult(ConsumerRecord<String, String> record) {
        JsonNode event = read(record.value());
        JsonNode payload = event.path("payload");
        switch (event.path("eventType").asString("")) {
            case "OwnerReviewSubmitted" ->
                    apply(record, payload, Outcome.REVIEW_SUBMITTED, readUuid(payload.path("approvalUuid")), null);
            case "OwnerReviewSubmissionFailed" ->
                    apply(record, payload, Outcome.REVIEW_SUBMISSION_FAILED, null, readReason(payload));
            default -> throw new InvalidKafkaEventException();
        }
    }

    private void apply(ConsumerRecord<String, String> record, JsonNode payload, Outcome outcome, UUID reference,
                       String reasonCode) {
        applications.apply(applicationUuid(record, payload), readUuid(payload.path("operatorUuid")),
                outcome, reference, reasonCode);
    }

    private static UUID applicationUuid(ConsumerRecord<String, String> record, JsonNode payload) {
        UUID applicationUuid = readUuid(payload.path("applicationUuid"));
        if (!applicationUuid.toString().equals(record.key())) {
            throw new InvalidKafkaEventException();
        }
        return applicationUuid;
    }

    private static List<UUID> fileUuids(JsonNode payload) {
        JsonNode files = payload.path("fileUuids");
        if (!files.isArray() || files.size() < 1 || files.size() > OwnerSignupDocument.MAX_COUNT) {
            throw new InvalidKafkaEventException();
        }
        List<UUID> fileUuids = new ArrayList<>(files.size());
        for (JsonNode file : files) {
            fileUuids.add(readUuid(file));
        }
        if (new HashSet<>(fileUuids).size() != fileUuids.size()) {
            throw new InvalidKafkaEventException();
        }
        return fileUuids;
    }

    private JsonNode read(String value) {
        if (value == null) {
            throw new InvalidKafkaEventException();
        }
        try {
            JsonNode event = json.readTree(value);
            JsonNode version = event.path("schemaVersion");
            if (!version.isIntegralNumber() || version.asLong() != 1 || !event.path("payload").isObject()) {
                throw new InvalidKafkaEventException();
            }
            readUuid(event.path("eventId"));
            return event;
        } catch (JacksonException exception) {
            throw new InvalidKafkaEventException();
        }
    }

    private static String readReason(JsonNode payload) {
        JsonNode reason = payload.path("reasonCode");
        if (!reason.isString() || !reason.stringValue().matches("[A-Z][A-Z0-9_]{0,79}")) {
            throw new InvalidKafkaEventException();
        }
        return reason.stringValue();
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
