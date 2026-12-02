package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.nirvana.auth.domain.MarketingConsent;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.signup.SignupCommand;
import com.nirvana.auth.repository.MarketingConsentRepository;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

class UserAccountServiceTest {
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final MarketingConsentRepository marketingConsents = mock(MarketingConsentRepository.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final UserAccountService service = new UserAccountService(accounts, marketingConsents, outbox,
            mock(ProcessedEventRepository.class), JsonMapper.builder().build(), new BCryptPasswordEncoder(4));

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
        verify(marketingConsents).save(saved.capture());
        return saved.getValue();
    }
}
