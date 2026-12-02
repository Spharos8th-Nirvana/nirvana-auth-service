package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.MarketingConsent;
import com.nirvana.auth.domain.OutboxEvent;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.account.MarketingConsentResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.MarketingConsentRepository;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class MarketingConsentServiceTest {
    private static final LocalDateTime SIGNUP = LocalDateTime.of(2026, 11, 30, 1, 2, 3);

    private final JsonMapper json = JsonMapper.builder().build();
    private final MarketingConsentRepository consents = mock(MarketingConsentRepository.class);
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final MarketingConsentService service = new MarketingConsentService(consents, accounts, outbox, json);

    private UserAccount account;

    @BeforeEach
    void setUp() {
        account = UserAccount.generalBuilder().email("user@example.com").passwordHash("hash")
                .phone("01012345678").requiredTermsAgreedAt(SIGNUP).build();
        when(accounts.findByUuid(account.getUuid())).thenReturn(Optional.of(account));
        when(accounts.findByUuidForUpdate(account.getUuid())).thenReturn(Optional.of(account));
        // JPA처럼 새 행 저장(insert)은 version 0을 두고, 기존 행 저장(update)은 version을 올린다.
        when(consents.saveAndFlush(any())).thenAnswer(invocation -> {
            MarketingConsent consent = invocation.getArgument(0);
            if (ReflectionTestUtils.getField(consent, "id") == null) {
                ReflectionTestUtils.setField(consent, "id", 1L);
            } else {
                int version = (int) ReflectionTestUtils.getField(consent, "version");
                ReflectionTestUtils.setField(consent, "version", version + 1);
            }
            return consent;
        });
    }

    @Test
    void returnsStoredConsent() {
        storedConsent(true, false);

        MarketingConsentResponse response = service.get(account.getUuid());

        assertThat(response.emailAllowed()).isTrue();
        assertThat(response.smsAllowed()).isFalse();
        assertThat(response.emailConsentedAt()).hasToString("2026-11-30T01:02:03Z");
        assertThat(response.smsConsentedAt()).isNull();
    }

    @Test
    void returnsAllDeclinedWhenConsentRowIsMissing() {
        when(consents.findByUserUuid(account.getUuid())).thenReturn(Optional.empty());

        assertThat(service.get(account.getUuid())).isEqualTo(MarketingConsentResponse.NONE);
    }

    @Test
    void rejectsMissingOrWithdrawnAccount() {
        when(accounts.findByUuid("missing")).thenReturn(Optional.empty());
        ReflectionTestUtils.setField(account, "status", UserAccount.Status.WITHDRAWN);

        assertUnauthorized(() -> service.get("missing"));
        assertUnauthorized(() -> service.change(account.getUuid(), true, null));
        verify(outbox, never()).save(any());
    }

    @Test
    void changesOnlyGivenItemAndRefreshesConsentTime() {
        storedConsent(false, true);

        MarketingConsentResponse response = service.change(account.getUuid(), true, null);

        assertThat(response.emailAllowed()).isTrue();
        assertThat(response.emailConsentedAt()).isAfter(SIGNUP.toInstant(java.time.ZoneOffset.UTC));
        assertThat(response.smsAllowed()).isTrue();
        assertThat(response.smsConsentedAt()).hasToString("2026-11-30T01:02:03Z");
        JsonNode payload = publishedPayload();
        assertThat(payload.path("emailAllowed").asBoolean()).isTrue();
        assertThat(payload.path("smsAllowed").asBoolean()).isTrue();
        assertThat(payload.path("sourceVersion").asLong()).isEqualTo(1);
    }

    @Test
    void keepsLastConsentTimeWhenWithdrawingConsent() {
        storedConsent(true, true);

        MarketingConsentResponse response = service.change(account.getUuid(), false, false);

        assertThat(response.emailAllowed()).isFalse();
        assertThat(response.smsAllowed()).isFalse();
        assertThat(response.emailConsentedAt()).hasToString("2026-11-30T01:02:03Z");
        assertThat(response.smsConsentedAt()).hasToString("2026-11-30T01:02:03Z");
        assertThat(publishedPayload().path("emailAllowed").asBoolean()).isFalse();
    }

    @Test
    void doesNotPublishWhenNothingChanges() {
        storedConsent(true, false);

        service.change(account.getUuid(), true, false);

        verify(consents, never()).saveAndFlush(any());
        verify(outbox, never()).save(any());
    }

    @Test
    void createsConsentRowForAccountWithoutOne() {
        when(consents.findByUserUuidForUpdate(account.getUuid())).thenReturn(Optional.empty());

        MarketingConsentResponse response = service.change(account.getUuid(), null, true);

        var order = inOrder(accounts, consents);
        order.verify(accounts).findByUuidForUpdate(account.getUuid());
        order.verify(consents).findByUserUuidForUpdate(account.getUuid());

        assertThat(response.emailAllowed()).isFalse();
        assertThat(response.smsAllowed()).isTrue();
        assertThat(publishedPayload().path("sourceVersion").asLong()).isEqualTo(1);
    }

    private void storedConsent(boolean emailAllowed, boolean smsAllowed) {
        MarketingConsent consent = MarketingConsent.atSignup(account, emailAllowed, smsAllowed, SIGNUP);
        ReflectionTestUtils.setField(consent, "id", 1L);
        when(consents.findByUserUuid(account.getUuid())).thenReturn(Optional.of(consent));
        when(consents.findByUserUuidForUpdate(account.getUuid())).thenReturn(Optional.of(consent));
    }

    private JsonNode publishedPayload() {
        var saved = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(saved.capture());
        JsonNode event = json.readTree(saved.getValue().getPayload());
        assertThat(event.path("eventType").stringValue()).isEqualTo("MarketingConsentChanged");
        assertThat(event.path("payload").path("userUuid").stringValue()).isEqualTo(account.getUuid());
        return event.path("payload");
    }

    private static void assertUnauthorized(Runnable call) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
    }
}
