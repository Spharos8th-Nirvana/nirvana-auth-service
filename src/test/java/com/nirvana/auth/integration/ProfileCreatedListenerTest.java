package com.nirvana.auth.integration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
    @ValueSource(strings = {"2", "\"1\"", "null"})
    void rejectsUnknownSchemaVersion(String schemaVersion) {
        assertInvalid(record(USER_UUID.toString(), ENVELOPE.replace("\"schemaVersion\":1",
                "\"schemaVersion\":" + schemaVersion)));
    }

    @Test
    void rejectsMissingFieldsAndMalformedMessages() {
        assertInvalid(record(USER_UUID.toString(), ENVELOPE.replace("\"eventId\"", "\"unknown\"")));
        assertInvalid(record(USER_UUID.toString(), ENVELOPE.replace("\"requestEventId\"", "\"unknown\"")));
        assertInvalid(record(USER_UUID.toString(), ENVELOPE.replace("\"payload\"", "\"unknown\"")));
        assertInvalid(record(USER_UUID.toString(), "not json"));
        assertInvalid(record(USER_UUID.toString(), null));
    }

    @Test
    void ignoresOtherEventType() {
        listener.receive(record(USER_UUID.toString(), ENVELOPE.replace("ProfileCreated", "ProfileDeleted")));

        verifyNoInteractions(accounts);
    }

    @Test
    void rejectsKeyMismatch() {
        assertInvalid(record(REQUEST_EVENT_ID.toString(), ENVELOPE));
    }

    private void assertInvalid(ConsumerRecord<String, String> record) {
        assertThatThrownBy(() -> listener.receive(record)).isInstanceOf(InvalidKafkaEventException.class);
        verifyNoInteractions(accounts);
    }

    private static ConsumerRecord<String, String> record(String key, String value) {
        return new ConsumerRecord<>("nirvana.member.profile-created", 0, 0L, key, value);
    }
}
