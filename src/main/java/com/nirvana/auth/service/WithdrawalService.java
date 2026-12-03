package com.nirvana.auth.service;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.UserAccountRepository;
import com.nirvana.auth.repository.WithdrawalRestrictionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class WithdrawalService {
    private static final int GRACE_PERIOD_DAYS = 7;

    private final UserAccountRepository accounts;
    private final WithdrawalRestrictionRepository restrictions;
    private final TransactionTemplate transaction;
    private final Clock clock;

    @Autowired
    public WithdrawalService(UserAccountRepository accounts, WithdrawalRestrictionRepository restrictions,
                             PlatformTransactionManager transactionManager) {
        this(accounts, restrictions, transactionManager, Clock.systemUTC());
    }

    WithdrawalService(UserAccountRepository accounts, WithdrawalRestrictionRepository restrictions,
                      PlatformTransactionManager transactionManager, Clock clock) {
        this.accounts = accounts;
        this.restrictions = restrictions;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setTimeout(10);
        this.clock = clock;
    }

    public Requested request(String uuid) {
        return transaction.execute(status -> {
            UserAccount account = lockAccount(uuid);
            if (account.getStatus() != Status.ACTIVE) {
                throw invalidStatus();
            }
            Instant requestedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
            account.requestWithdrawal(LocalDateTime.ofInstant(requestedAt, ZoneOffset.UTC));
            accounts.flush();
            restrictions.restrict(uuid);
            return new Requested(account.getStatus(), requestedAt, gracePeriodEndsAt(requestedAt));
        });
    }

    public Status cancel(String uuid) {
        boolean needsCleanup = Boolean.TRUE.equals(transaction.execute(status -> {
            UserAccount account = lockAccount(uuid);
            if (account.getStatus() == Status.ACTIVE && restrictions.clear(uuid)) {
                // Allow a retry after a previous cancellation committed but Redis cleanup failed.
                return false;
            }
            LocalDateTime requestedAt = account.getWithdrawalRequestedAt();
            if (account.getStatus() != Status.WITHDRAWN_PENDING || requestedAt == null
                    || !clock.instant().isBefore(gracePeriodEndsAt(requestedAt.toInstant(ZoneOffset.UTC)))) {
                throw invalidStatus();
            }
            account.cancelWithdrawal();
            return true;
        }));
        if (needsCleanup) {
            transaction.executeWithoutResult(status -> {
                // Recheck under the row lock so a concurrent new request keeps its Redis restriction.
                if (lockAccount(uuid).getStatus() == Status.ACTIVE) {
                    restrictions.clear(uuid);
                }
            });
        }
        return Status.ACTIVE;
    }

    private UserAccount lockAccount(String uuid) {
        return accounts.findByUuidForUpdate(uuid)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    private static Instant gracePeriodEndsAt(Instant requestedAt) {
        return requestedAt.plus(GRACE_PERIOD_DAYS, ChronoUnit.DAYS);
    }

    private static BusinessException invalidStatus() {
        return new BusinessException(ErrorCode.INVALID_ACCOUNT_STATUS);
    }

    public record Requested(Status status, Instant withdrawalRequestedAt, Instant gracePeriodEndsAt) {
    }
}
