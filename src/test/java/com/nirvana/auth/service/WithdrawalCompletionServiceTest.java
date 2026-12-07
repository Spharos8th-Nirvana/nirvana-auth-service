package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.config.JwtProperties;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.exception.WithdrawalCompletionException;
import com.nirvana.auth.exception.WithdrawalCompletionException.Step;
import com.nirvana.auth.repository.UserAccountRepository;
import com.nirvana.auth.repository.WithdrawalRestrictionRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class WithdrawalCompletionServiceTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 8, 0);
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final WithdrawalCompletionGateway gateway = mock(WithdrawalCompletionGateway.class);
    private final MarketingConsentService marketing = mock(MarketingConsentService.class);
    private final SessionService sessions = mock(SessionService.class);
    private final WithdrawalRestrictionRepository restrictions = mock(WithdrawalRestrictionRepository.class);
    private final WithdrawalCompletionService service = new WithdrawalCompletionService(accounts, gateway,
            marketing, sessions, restrictions, new JwtProperties("auth", "test", "unused", Duration.ofMinutes(15)));
    private final UserAccount account = UserAccount.general("member@example.invalid", "hash", "01012345678",
            UserAccount.Gender.MALE, NOW.minusDays(30));
    private final String uuid = account.getUuid();

    @BeforeEach
    void setUp() {
        account.requestWithdrawal(NOW.minusDays(7));
        when(accounts.findByUuidForUpdate(uuid)).thenReturn(Optional.of(account));
    }

    @Test
    void completesOnlyOnceAfterEligibilityAndAnonymization() {
        when(gateway.isEligible(uuid)).thenReturn(true);

        assertThat(service.complete(uuid, NOW)).isTrue();
        assertThat(service.complete(uuid, NOW)).isFalse();

        assertThat(account.getStatus()).isEqualTo(Status.WITHDRAWN);
        assertThat(account.getUuid()).isEqualTo(uuid);
        assertThat(account.getEmail()).isEqualTo("withdrawn-" + uuid + "@invalid.nirvana");
        assertThat(account.passwordHash()).isEmpty();
        assertThat(account.getPhone()).isEmpty();
        assertThat(account.getGender()).isNull();
        verify(gateway).anonymizeProfile(uuid);
        verify(marketing).revokeForWithdrawal(account, NOW);
        verify(accounts).deleteSocialAccounts(uuid);
        verify(sessions).revokeAllSessions(uuid);
        verify(restrictions).blockWithdrawnAccount(uuid, Duration.ofMinutes(16));
    }

    @Test
    void keepsPendingWhenBookingIsNotEligible() {
        assertThat(service.complete(uuid, NOW)).isFalse();
        assertThat(account.getStatus()).isEqualTo(Status.WITHDRAWN_PENDING);
        verifyNoInteractions(marketing, sessions, restrictions);
    }

    @Test
    void keepsPendingWhenMemberAnonymizationFails() {
        when(gateway.isEligible(uuid)).thenReturn(true);
        doThrow(new ResourceAccessException("Member unavailable")).when(gateway).anonymizeProfile(uuid);

        assertThatThrownBy(() -> service.complete(uuid, NOW))
                .isInstanceOf(WithdrawalCompletionException.class)
                .satisfies(e -> assertThat(((WithdrawalCompletionException) e).step())
                        .isEqualTo(Step.MEMBER_ANONYMIZATION))
                .hasCauseInstanceOf(ResourceAccessException.class);
        assertThat(account.getStatus()).isEqualTo(Status.WITHDRAWN_PENDING);
        assertThat(account.getEmail()).isEqualTo("member@example.invalid");
        verifyNoInteractions(marketing, sessions, restrictions);
    }

    @Test
    void keepsPendingWhenBookingIsUnavailable() {
        when(gateway.isEligible(uuid)).thenThrow(new ResourceAccessException("Booking unavailable"));

        assertThatThrownBy(() -> service.complete(uuid, NOW))
                .isInstanceOf(WithdrawalCompletionException.class)
                .satisfies(e -> assertThat(((WithdrawalCompletionException) e).step())
                        .isEqualTo(Step.BOOKING_ELIGIBILITY));
        assertThat(account.getStatus()).isEqualTo(Status.WITHDRAWN_PENDING);
        verifyNoInteractions(marketing, sessions, restrictions);
    }

    @Test
    void waitsUntilSevenDayBoundary() {
        assertThat(service.complete(uuid, NOW.minusSeconds(1))).isFalse();
        verifyNoInteractions(gateway, marketing, sessions, restrictions);
    }
}
