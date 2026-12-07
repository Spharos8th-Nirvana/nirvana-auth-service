package com.nirvana.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class OutboxEventTest {
    @Test
    void stopsPublishingAfterTenRetries() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 3, 0, 0);
        var event = new OutboxEvent("event-id", "USER", "user-id",
                "ProfileCreationRequested", "{}", now);

        for (int failure = 1; failure <= 10; failure++) {
            assertThat(event.recordPublishFailure(now, "TimeoutException")).isFalse();
        }
        assertThat(event.recordPublishFailure(now, "TimeoutException")).isTrue();
    }
}
