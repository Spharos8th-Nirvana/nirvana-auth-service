package com.nirvana.auth.integration;

import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.exception.WithdrawalCompletionException;
import com.nirvana.auth.repository.UserAccountRepository;
import com.nirvana.auth.repository.WithdrawalRestrictionRepository;
import com.nirvana.auth.service.WithdrawalCompletionService;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "auth.withdrawal-completion", name = "enabled", havingValue = "true")
class WithdrawalCompletionScheduler {
    private static final PageRequest BATCH = PageRequest.of(0, 100);
    private final UserAccountRepository accounts;
    private final WithdrawalCompletionService completion;
    private final WithdrawalRestrictionRepository restrictions;

    @Scheduled(fixedDelayString = "${auth.withdrawal-completion.interval-ms:3600000}")
    void processExpiredWithdrawals() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime cutoff = WithdrawalCompletionService.cutoff(now);
        String after = "";
        while (true) {
            var candidates = accounts.findWithdrawalCandidates(Status.WITHDRAWN_PENDING, cutoff, after, BATCH);
            candidates.forEach(uuid -> complete(uuid, now));
            if (candidates.size() < BATCH.getPageSize()) {
                return;
            }
            after = candidates.getLast();
        }
    }

    private void complete(String uuid, LocalDateTime now) {
        try {
            if (completion.complete(uuid, now)) {
                restrictions.clear(uuid);
            }
        } catch (WithdrawalCompletionException exception) {
            log.warn("Withdrawal completion deferred. step={} userUuid={} cause={}", exception.step(), uuid,
                    exception.getCause().getClass().getSimpleName());
        } catch (RuntimeException exception) {
            log.warn("Withdrawal completion deferred. step=UNKNOWN userUuid={} cause={}", uuid,
                    exception.getClass().getSimpleName());
        }
    }
}
