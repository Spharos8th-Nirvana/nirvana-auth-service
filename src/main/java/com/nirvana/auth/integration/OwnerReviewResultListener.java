package com.nirvana.auth.integration;

import com.nirvana.auth.dto.event.EventEnvelope;
import com.nirvana.auth.service.OwnerReviewResultService;
import com.nirvana.auth.service.OwnerReviewResultService.Decision;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "auth.owner-review.events-enabled", havingValue = "true")
class OwnerReviewResultListener {
    private static final TypeReference<EventEnvelope<ReviewResult>> EVENT_TYPE = new TypeReference<>() {};
    private final ObjectMapper json;
    private final OwnerReviewResultService results;

    @KafkaListener(topics = "${auth.owner-review.result-topic}", groupId = "${auth.owner-review.result-group-id}")
    void receive(ConsumerRecord<String, String> record) {
        if (record.value() == null) {
            return;
        }
        EventEnvelope<ReviewResult> event;
        UUID eventId;
        try {
            event = json.readValue(record.value(), EVENT_TYPE);
            if (event == null || event.eventId() == null || event.payload() == null
                    || event.payload().operatorUuid() == null || event.schemaVersion() != 1) {
                logInvalidRecord(record);
                return;
            }
            eventId = UUID.fromString(event.eventId());
        } catch (JacksonException | IllegalArgumentException exception) {
            logInvalidRecord(record);
            return;
        }

        for (Decision decision : Decision.values()) {
            if (decision.eventType().equals(event.eventType())) {
                results.apply(eventId, event.payload().operatorUuid(), decision, event.payload().rejectReason());
                return;
            }
        }
    }

    private void logInvalidRecord(ConsumerRecord<String, String> record) {
        log.warn("Discarding invalid owner review result. topic={} partition={} offset={}",
                record.topic(), record.partition(), record.offset());
    }

    private record ReviewResult(UUID operatorUuid, String rejectReason) {
    }
}
