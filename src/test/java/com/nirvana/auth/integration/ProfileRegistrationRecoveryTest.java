package com.nirvana.auth.integration;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.event.ProfileCreationRequested;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ProfileRegistrationRecoveryTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 6, 9, 0);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final ProfileRegistrationRecovery recovery = new ProfileRegistrationRecovery(outbox, accounts,
            Clock.fixed(Instant.from(NOW.atOffset(ZoneOffset.UTC)), ZoneOffset.UTC));

    @Test
    void requeuesProfileEventsPublishedMoreThanTenMinutesAgo() {
        recovery.requeueUnacknowledgedProfiles();

        verify(outbox).requeueUnacknowledgedProfiles(ProfileCreationRequested.TYPE, NOW.minusMinutes(10), NOW);
    }

    @Test
    void countsRegistrationsPendingMoreThanOneDay() {
        recovery.reportOverdueRegistrations();

        verify(accounts).countByStatusAndRequiredTermsAgreedAtBefore(
                UserAccount.Status.PENDING_REGISTRATION, NOW.minusHours(24));
    }
}
