package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.MarketingConsent;
import com.nirvana.auth.domain.OutboxEvent;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.signup.SignupCommand;
import com.nirvana.auth.repository.MarketingConsentRepository;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class UserAccountServiceTest {
    private final JsonMapper json = JsonMapper.builder().build();
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final MarketingConsentRepository marketingConsents = mock(MarketingConsentRepository.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final UserAccountService service = new UserAccountService(accounts,
            new MarketingConsentService(marketingConsents, accounts, outbox, json), outbox,
            mock(ProcessedEventRepository.class), json, new BCryptPasswordEncoder(4), mock(com.nirvana.auth.repository.SocialAccountRepository.class));

    @BeforeEach
    void returnSavedConsent() {
        when(marketingConsents.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void storesSelectedGender() {
        register(UserAccount.Gender.FEMALE, false, false);

        assertThat(savedAccount().getGender()).isEqualTo(UserAccount.Gender.FEMALE);
    }

    @Test
    void storesNullWhenGenderIsOmitted() {
        register(null, false, false);

        assertThat(savedAccount().getGender()).isNull();
    }

    @Test
    void storesAgreedMarketingConsentsWithSignupTime() {
        register(null, true, true);

        MarketingConsent consent = savedConsent();
        assertThat(consent.isEmailAllowed()).isTrue();
        assertThat(consent.isSmsAllowed()).isTrue();
        assertThat(consent.getEmailConsentedAt()).isEqualTo(savedAccount().getRequiredTermsAgreedAt());
        assertThat(consent.getSmsConsentedAt()).isEqualTo(savedAccount().getRequiredTermsAgreedAt());
    }

    @Test
    void storesDeclinedMarketingConsentsWithoutConsentTime() {
        register(null, false, false);

        MarketingConsent consent = savedConsent();
        assertThat(consent.isEmailAllowed()).isFalse();
        assertThat(consent.isSmsAllowed()).isFalse();
        assertThat(consent.getEmailConsentedAt()).isNull();
        assertThat(consent.getSmsConsentedAt()).isNull();
    }

    @Test
    void storesEachMarketingConsentIndependently() {
        register(null, true, false);

        MarketingConsent consent = savedConsent();
        assertThat(consent.isEmailAllowed()).isTrue();
        assertThat(consent.getEmailConsentedAt()).isNotNull();
        assertThat(consent.isSmsAllowed()).isFalse();
        assertThat(consent.getSmsConsentedAt()).isNull();
    }

    @Test
    void appendsMarketingConsentChangedInCommonEnvelope() {
        register(null, true, false);

        JsonNode event = outboxPayload("MarketingConsentChanged");
        assertThat(event.path("eventId").stringValue()).isNotBlank();
        assertThat(event.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(event.path("occurredAt").stringValue()).endsWith("Z");
        assertThat(event.path("producer").stringValue()).isEqualTo("auth-service");
        assertThat(event.has("traceparent")).isTrue();
        JsonNode payload = event.path("payload");
        assertThat(payload.path("userUuid").stringValue()).isEqualTo(savedAccount().getUuid());
        assertThat(payload.path("emailAllowed").asBoolean()).isTrue();
        assertThat(payload.path("smsAllowed").asBoolean()).isFalse();
        assertThat(payload.path("sourceVersion").asLong()).isZero();
    }

    @Test
    void appendsProfileCreationRequestedInCommonEnvelope() {
        register(null, false, false);

        JsonNode event = outboxPayload("ProfileCreationRequested");
        assertThat(event.path("eventId").stringValue()).isNotBlank();
        assertThat(event.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(event.path("occurredAt").stringValue()).endsWith("Z");
        assertThat(event.path("producer").stringValue()).isEqualTo("auth-service");
        assertThat(event.has("traceparent")).isTrue();
        assertThat(event.size()).isEqualTo(7);
        JsonNode payload = event.path("payload");
        assertThat(payload.path("userUuid").stringValue()).isEqualTo(savedAccount().getUuid());
        assertThat(payload.path("name").stringValue()).isEqualTo("홍길동");
        assertThat(payload.path("countryCode").stringValue()).isEqualTo("KR");
        assertThat(payload.size()).isEqualTo(3);
        var saved = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox, atLeastOnce()).save(saved.capture());
        assertThat(saved.getAllValues())
                .filteredOn(row -> row.getEventId().equals(event.path("eventId").stringValue()))
                .singleElement()
                .satisfies(row -> assertThat(row.getAggregateUuid()).isEqualTo(savedAccount().getUuid()));
    }

    @Test
    void appendsMarketingConsentChangedEvenWhenNothingIsAgreed() {
        register(null, false, false);

        JsonNode payload = outboxPayload("MarketingConsentChanged").path("payload");
        assertThat(payload.path("emailAllowed").asBoolean()).isFalse();
        assertThat(payload.path("smsAllowed").asBoolean()).isFalse();
    }

    private void register(UserAccount.Gender gender, boolean emailMarketingAgree, boolean smsMarketingAgree) {
        service.register(new SignupCommand("user@example.com", "Password1!", "01012345678", gender,
                "홍길동", "KR", emailMarketingAgree, smsMarketingAgree, UUID.randomUUID()));
    }

    private UserAccount savedAccount() {
        var saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(accounts).save(saved.capture());
        return saved.getValue();
    }

    private MarketingConsent savedConsent() {
        var saved = ArgumentCaptor.forClass(MarketingConsent.class);
        verify(marketingConsents).saveAndFlush(saved.capture());
        return saved.getValue();
    }

    private JsonNode outboxPayload(String eventType) {
        var saved = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox, atLeastOnce()).save(saved.capture());
        List<JsonNode> events = saved.getAllValues().stream()
                .map(event -> json.readTree(event.getPayload()))
                .filter(event -> eventType.equals(event.path("eventType").stringValue()))
                .toList();
        assertThat(events).hasSize(1);
        return events.getFirst();
    }
}
