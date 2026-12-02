package com.nirvana.auth.dto.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Kafka 이벤트 공통 형식 (AUTH-102). 이벤트별 데이터는 payload에만 넣고, outboxEvents.payload에는 이 envelope 전체를 저장한다.
 * traceparent는 분산 추적을 도입하기 전까지 null이다.
 */
public record EventEnvelope<T>(String eventId, String eventType, int schemaVersion, Instant occurredAt,
                               String producer, String traceparent, T payload) {
    public static final String PRODUCER = "auth-service";

    public static <T> EventEnvelope<T> of(String eventType, int schemaVersion, Instant occurredAt, T payload) {
        return new EventEnvelope<>(UUID.randomUUID().toString(), eventType, schemaVersion, occurredAt, PRODUCER,
                null, payload);
    }
}
