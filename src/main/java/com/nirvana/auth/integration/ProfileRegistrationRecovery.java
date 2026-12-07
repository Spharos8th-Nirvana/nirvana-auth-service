package com.nirvana.auth.integration;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.event.ProfileCreationRequested;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 프로필 생성 완료(ProfileCreated)를 받지 못한 가입 대기 계정을 복구한다(AUTH-19 ⑤⑥).
 * 계정은 자동 삭제하지 않는다. 같은 eventId로 다시 보내면 Member가 중복으로 보고 ProfileCreated를 다시 발행한다(AUTH-19 ③).
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "auth.outbox", name = "publishing-enabled", matchIfMissing = true)
public class ProfileRegistrationRecovery {
    static final Duration REPUBLISH_AFTER = Duration.ofMinutes(10);
    static final Duration ALERT_AFTER = Duration.ofHours(24);

    private final OutboxEventRepository outbox;
    private final UserAccountRepository accounts;
    private final Clock clock;

    @Autowired
    public ProfileRegistrationRecovery(OutboxEventRepository outbox, UserAccountRepository accounts) {
        this(outbox, accounts, Clock.systemUTC());
    }

    ProfileRegistrationRecovery(OutboxEventRepository outbox, UserAccountRepository accounts, Clock clock) {
        this.outbox = outbox;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void requeueUnacknowledgedProfiles() {
        LocalDateTime now = LocalDateTime.now(clock);
        int requeued = outbox.requeueUnacknowledgedProfiles(ProfileCreationRequested.TYPE,
                now.minus(REPUBLISH_AFTER), now);
        if (requeued > 0) {
            log.warn("Requeued unacknowledged profile creation events: eventCount={}", requeued);
        }
    }

    @Scheduled(fixedDelay = 3_600_000)
    public void reportOverdueRegistrations() {
        long overdue = accounts.countByStatusAndRequiredTermsAgreedAtBefore(
                UserAccount.Status.PENDING_REGISTRATION, LocalDateTime.now(clock).minus(ALERT_AFTER));
        if (overdue > 0) {
            log.error("Profile registration pending for more than 24 hours: accountCount={}", overdue);
        }
    }
}
