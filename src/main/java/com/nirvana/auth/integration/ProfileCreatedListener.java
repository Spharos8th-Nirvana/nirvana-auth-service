package com.nirvana.auth.integration;

import com.nirvana.auth.service.UserAccountService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Member의 가입 프로필 생성 완료(ProfileCreated, Kafka 통합본 2번)를 받아 계정을 ACTIVE로 바꾼다.
 * 공통 봉투(AUTH-102)는 eventId를 최상위에서, userUuid·requestEventId를 payload에서 읽는다. payload 객체가 있으면 봉투다.
 * 전환 기간에는 payload 없는 옛 평면 형식도 받는다. Member outbox에 옛 형식 PENDING 행이 없어지면 평면 형식 읽기를 지운다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class ProfileCreatedListener {
    private static final String EVENT_TYPE = "ProfileCreated";
    private static final int SUPPORTED_SCHEMA_VERSION = 1;

    private final ObjectMapper json;
    private final UserAccountService accounts;

    @KafkaListener(topics = "${auth.profile-completion.topic}", groupId = "${auth.profile-completion.group-id}")
    void receive(ConsumerRecord<String, String> record) {
        if (record.value() == null) {
            return;
        }
        ProfileCreated event;
        try {
            event = read(record.value());
        } catch (JacksonException | IllegalArgumentException exception) {
            logInvalidRecord(record);
            return;
        }
        if (event == null || !EVENT_TYPE.equals(event.eventType()) || event.userUuid() == null
                || event.requestEventId() == null || !event.userUuid().toString().equals(record.key())) {
            logInvalidRecord(record);
            return;
        }
        accounts.activateRegistration(event.eventId(), event.userUuid());
    }

    /** 봉투면 최상위 eventId·eventType과 payload 필드를 합친다. 모르는 schemaVersion이나 객체가 아닌 payload는 null이다. */
    private ProfileCreated read(String value) {
        JsonNode message = json.readTree(value);
        if (message == null || !message.isObject()) {
            return null;
        }
        if (!message.has("payload")) {
            return json.treeToValue(message, ProfileCreated.class);
        }
        JsonNode payload = message.path("payload");
        JsonNode schemaVersion = message.path("schemaVersion");
        if (!payload.isObject() || !schemaVersion.isIntegralNumber()
                || schemaVersion.asLong() != SUPPORTED_SCHEMA_VERSION) {
            return null;
        }
        Payload fields = json.treeToValue(payload, Payload.class);
        return new ProfileCreated(uuid(message.path("eventId")), text(message.path("eventType")),
                fields.userUuid(), fields.requestEventId());
    }

    private static UUID uuid(JsonNode node) {
        return node.isString() ? UUID.fromString(node.stringValue()) : null;
    }

    private static String text(JsonNode node) {
        return node.isString() ? node.stringValue() : null;
    }

    private void logInvalidRecord(ConsumerRecord<String, String> record) {
        log.warn("Discarding invalid profile completion. topic={} partition={} offset={}",
                record.topic(), record.partition(), record.offset());
    }

    /** eventId는 Member Outbox 발행부터 들어온다. 그 전 평면 형식은 null이다. */
    private record ProfileCreated(UUID eventId, String eventType, UUID userUuid, UUID requestEventId) {
    }

    private record Payload(UUID userUuid, UUID requestEventId) {
    }
}
