package com.nirvana.auth.integration;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.event.ProfileCreationRequested;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(prefix = "auth.outbox", name = "publishing-enabled", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class ProfileRegistrationRecovery {
    private final OutboxEventRepository outbox;
    private final UserAccountRepository accounts;

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void requeueUnacknowledgedProfiles() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        outbox.requeueUnacknowledgedProfiles(ProfileCreationRequested.TYPE, now.minusMinutes(10), now);
    }

    @Scheduled(fixedDelay = 3_600_000)
    public void reportOverdueRegistrations() {
        long overdue = accounts.countByStatusAndRequiredTermsAgreedAtBefore(
                UserAccount.Status.PENDING_REGISTRATION, LocalDateTime.now(ZoneOffset.UTC).minusHours(24));
        if (overdue > 0) {
            log.error("Profile registration pending for more than 24 hours: accountCount={}", overdue);
        }
    }
}
