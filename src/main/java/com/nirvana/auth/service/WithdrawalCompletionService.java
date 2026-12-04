package com.nirvana.auth.service;

import com.nirvana.auth.config.JwtProperties;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.repository.UserAccountRepository;
import com.nirvana.auth.repository.WithdrawalRestrictionRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "auth.withdrawal-completion", name = "enabled", havingValue = "true")
public class WithdrawalCompletionService {
    private static final Duration TOKEN_CLOCK_MARGIN = Duration.ofMinutes(1);
    private final UserAccountRepository accounts;
    private final WithdrawalCompletionGateway gateway;
    private final MarketingConsentService marketingConsents;
    private final SessionService sessions;
    private final WithdrawalRestrictionRepository restrictions;
    private final JwtProperties jwt;

    @Transactional(timeout = 15)
    public boolean complete(String uuid, LocalDateTime now) {
        UserAccount account = accounts.findByUuidForUpdate(uuid).orElse(null);
        if (account == null || account.getStatus() != Status.WITHDRAWN_PENDING
                || account.getWithdrawalRequestedAt() == null
                || account.getWithdrawalRequestedAt().isAfter(cutoff(now))) {
            return false;
        }
        if (!gateway.isEligible(uuid)) {
            return false;
        }

        gateway.anonymizeProfile(uuid);
        marketingConsents.revokeForWithdrawal(account, now);
        accounts.deleteSocialAccounts(uuid);
        account.completeWithdrawal(now);
        accounts.flush();
        sessions.revokeAllSessions(uuid);
        restrictions.blockWithdrawnAccount(uuid, jwt.accessTokenTtl().plus(TOKEN_CLOCK_MARGIN));
        return true;
    }

    public static LocalDateTime cutoff(LocalDateTime now) {
        return now.minusDays(WithdrawalService.GRACE_PERIOD_DAYS);
    }
}
