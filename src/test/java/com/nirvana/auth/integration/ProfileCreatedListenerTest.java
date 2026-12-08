package com.nirvana.auth.integration;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.nirvana.auth.service.UserAccountService;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class ProfileCreatedListenerTest {
    private static final UUID EVENT_ID = UUID.fromString("6f1c2a9e-0b7d-4a51-9a3e-2f4c8d1b7e10");
    private static final UUID USER_UUID = UUID.fromString("74497355-d7cb-494f-8220-e9eb186c1e8c");
    private static final UUID REQUEST_EVENT_ID = UUID.fromString("bc3988dd-fd56-4eed-b359-ee6d63b7076a");
    private static final String ENVELOPE = """
            {"eventId":"6f1c2a9e-0b7d-4a51-9a3e-2f4c8d1b7e10","eventType":"ProfileCreated","schemaVersion":1,
             "occurredAt":"2026-12-08T03:21:00.123Z","producer":"member-service","traceparent":null,
             "payload":{"userUuid":"74497355-d7cb-494f-8220-e9eb186c1e8c",
              "requestEventId":"bc3988dd-fd56-4eed-b359-ee6d63b7076a"}}
            """;
    private static final String FLAT = """
            {"eventId":"6f1c2a9e-0b7d-4a51-9a3e-2f4c8d1b7e10","eventType":"ProfileCreated",
             "userUuid":"74497355-d7cb-494f-8220-e9eb186c1e8c","requestEventId":"bc3988dd-fd56-4eed-b359-ee6d63b7076a"}
            """;

    private final UserAccountService accounts = mock(UserAccountService.class);
    private final ProfileCreatedListener listener = new ProfileCreatedListener(JsonMapper.builder().build(), accounts);

    @Test
    void activatesAccountFromEnvelope() {
        listener.receive(record(USER_UUID.toString(), ENVELOPE));

        verify(accounts).activateRegistration(EVENT_ID, USER_UUID);
    }

    @Test
    void ignoresUnknownPayloadFields() {
        listener.receive(record(USER_UUID.toString(),
                ENVELOPE.replace("\"requestEventId\"", "\"newField\":1,\"requestEventId\"")));

        verify(accounts).activateRegistration(EVENT_ID, USER_UUID);
    }

    @Test
    void stillActivatesAccountFromFlatFormatDuringTransition() {
        listener.receive(record(USER_UUID.toString(), FLAT));

        verify(accounts).activateRegistration(EVENT_ID, USER_UUID);
    }

    @Test
    void activatesFlatFormatWithoutEventIdFromBeforeOutbox() {
        listener.receive(record(USER_UUID.toString(), FLAT.replace(
                "\"eventId\":\"6f1c2a9e-0b7d-4a51-9a3e-2f4c8d1b7e10\",", "")));

        verify(accounts).activateRegistration(null, USER_UUID);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"schemaVersion\":2", "\"schemaVersion\":\"1\"", "\"schemaVersion\":null"})
    void skipsUnknownSchemaVersion(String schemaVersion) {
        listener.receive(record(USER_UUID.toString(), ENVELOPE.replace("\"schemaVersion\":1", schemaVersion)));

        verifyNoInteractions(accounts);
    }

    @Test
    void skipsEnvelopeWithMissingFieldsOrNonObjectPayload() {
        listener.receive(record(USER_UUID.toString(), ENVELOPE.replace(
                "\"requestEventId\":\"" + REQUEST_EVENT_ID + "\"", "\"otherField\":\"x\"")));
        listener.receive(record(USER_UUID.toString(), """
                {"eventId":"%s","eventType":"ProfileCreated","schemaVersion":1,"payload":"x"}
                """.formatted(EVENT_ID)));
        listener.receive(record(USER_UUID.toString(), "not json"));

        verifyNoInteractions(accounts);
    }

    @Test
    void skipsOtherEventTypeAndKeyMismatch() {
        listener.receive(record(USER_UUID.toString(), ENVELOPE.replace("\"ProfileCreated\"", "\"ProfileDeleted\"")));
        listener.receive(record(REQUEST_EVENT_ID.toString(), ENVELOPE));

        verifyNoInteractions(accounts);
    }

    private static ConsumerRecord<String, String> record(String key, String value) {
        return new ConsumerRecord<>("nirvana.member.profile-created", 0, 0L, key, value);
    }
}
