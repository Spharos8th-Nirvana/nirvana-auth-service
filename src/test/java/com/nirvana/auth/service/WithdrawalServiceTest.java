package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class WithdrawalServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-03T08:00:00Z");
    private final UserAccount account = UserAccount.general("member@example.invalid", "hash",
            "01012345678", null, LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
    private final String uuid = account.getUuid();
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final WithdrawalRestrictionRepository restrictions = mock(WithdrawalRestrictionRepository.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final WithdrawalService service = new WithdrawalService(
            accounts, restrictions, transactions, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(accounts.findByUuidForUpdate(uuid)).thenReturn(Optional.of(account));
        when(transactions.getTransaction(any())).thenAnswer(ignored -> new SimpleTransactionStatus());
        ReflectionTestUtils.setField(account, "status", Status.ACTIVE);
    }

    @Test
    void requestsWithdrawalAndRestrictsAccessBeforeCommit() {
        var requested = service.request(uuid);

        assertThat(requested.status()).isEqualTo(Status.WITHDRAWN_PENDING);
        assertThat(requested.withdrawalRequestedAt()).isEqualTo(NOW);
        assertThat(requested.gracePeriodEndsAt()).isEqualTo(Instant.parse("2026-12-10T08:00:00Z"));
        assertThat(account.getWithdrawalRequestedAt()).isEqualTo(LocalDateTime.ofInstant(NOW, ZoneOffset.UTC));
        var order = inOrder(accounts, restrictions, transactions);
        order.verify(accounts).flush();
        order.verify(restrictions).restrict(uuid);
        order.verify(transactions).commit(any());
    }

    @Test
    void cancelsBeforeDeadlineAndClearsRestrictionAfterCommit() {
        account.requestWithdrawal(LocalDateTime.of(2026, 11, 26, 8, 0, 1));

        assertThat(service.cancel(uuid)).isEqualTo(Status.ACTIVE);
        assertThat(account.getWithdrawalRequestedAt()).isNull();
        var order = inOrder(transactions, restrictions);
        order.verify(transactions).commit(any());
        order.verify(restrictions).clear(uuid);
    }

    @Test
    void rejectsCancellationAtExactDeadline() {
        account.requestWithdrawal(LocalDateTime.of(2026, 11, 26, 8, 0));

        assertInvalidStatus(() -> service.cancel(uuid));
        assertThat(account.getStatus()).isEqualTo(Status.WITHDRAWN_PENDING);
        verifyNoInteractions(restrictions);
    }

    @Test
    void rejectsDuplicateRequestWithoutResettingDeadline() {
        var requestedAt = LocalDateTime.of(2026, 12, 1, 8, 0);
        account.requestWithdrawal(requestedAt);

        assertInvalidStatus(() -> service.request(uuid));
        assertThat(account.getWithdrawalRequestedAt()).isEqualTo(requestedAt);
        verifyNoInteractions(restrictions);
    }

    @Test
    void retriesCleanupWhenCancellationAlreadyCommitted() {
        when(restrictions.clear(uuid)).thenReturn(true, false);

        assertThat(service.cancel(uuid)).isEqualTo(Status.ACTIVE);
        assertInvalidStatus(() -> service.cancel(uuid));
    }

    private void assertInvalidStatus(Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_ACCOUNT_STATUS));
    }
}
