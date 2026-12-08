package com.nirvana.auth.integration;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.nirvana.auth.service.OwnerReviewResultService;
import com.nirvana.auth.service.OwnerReviewResultService.Decision;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.json.JsonMapper;

class OwnerReviewResultListenerTest {
    private final OwnerReviewResultService results = mock(OwnerReviewResultService.class);
    private final OwnerReviewResultListener listener = new OwnerReviewResultListener(JsonMapper.builder().build(), results);

    @ParameterizedTest
    @EnumSource(Decision.class)
    void routesReviewResultFromEnvelope(Decision decision) {
        UUID eventId = UUID.randomUUID();
        UUID operatorUuid = UUID.randomUUID();
        var body = """
                {"eventId":"%s","eventType":"%s","schemaVersion":1,"payload":{"operatorUuid":"%s","rejectReason":"서류 확인 필요"}}
                """.formatted(eventId, decision.eventType(), operatorUuid);

        listener.receive(new ConsumerRecord<>("owner-reviews", 0, 0L, operatorUuid.toString(), body));

        verify(results).apply(eventId, operatorUuid, decision, "서류 확인 필요");
    }

    @Test
    void ignoresMalformedEvent() {
        listener.receive(new ConsumerRecord<>("owner-reviews", 0, 0L, "key",
                "{\"eventType\":\"BusinessRejected\",\"schemaVersion\":1}"));

        verifyNoInteractions(results);
    }
}
