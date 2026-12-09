package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.UUID;

import com.nirvana.auth.domain.SocialIdentity;
import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.signup.SignupCommand;
import com.nirvana.auth.dto.signup.SignupResult;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.SocialAccountRepository;
import com.nirvana.auth.repository.SocialOAuthRedisRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class SocialSignupServiceTest {

    private static final String EMAIL = "member@example.com";
    private static final String SUBJECT = "google-subject";

    private final SocialOAuthRedisRepository proofs = mock(SocialOAuthRedisRepository.class);
    private final SocialAccountRepository socialAccounts = mock(SocialAccountRepository.class);
    private final UserAccountService accounts = mock(UserAccountService.class);
    private final SignupEmailVerificationService verification = mock(SignupEmailVerificationService.class);
    private final SocialSignupService service = new SocialSignupService(proofs, socialAccounts, accounts, verification);
    private final UUID token = UUID.randomUUID();
    private final SignupCommand command = new SignupCommand(EMAIL, null, "01012345678", null, "Member",
            null, false, false, null);

    @Test
    void signsUpWithMatchingVerifiedEmail() {
        stubProof(EMAIL, true);
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);
        var result = new SignupResult(UUID.randomUUID().toString(), UserAccount.Status.PENDING_REGISTRATION);
        when(accounts.registerSocial(command, SocialProvider.GOOGLE, SUBJECT)).thenReturn(result);

        assertThat(service.signup(token, command)).isEqualTo(result);
        verify(proofs).consumeSignup(token);
        verifyNoInteractions(verification);
    }

    @Test
    void signsUpWithMatchingNaverEmailWithoutServiceVerification() {
        stubProof(SocialProvider.NAVER, EMAIL, false);
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);
        var result = new SignupResult(UUID.randomUUID().toString(), UserAccount.Status.PENDING_REGISTRATION);
        when(accounts.registerSocial(command, SocialProvider.NAVER, SUBJECT)).thenReturn(result);

        assertThat(service.signup(token, command)).isEqualTo(result);
        verify(proofs).consumeSignup(token);
        verifyNoInteractions(verification);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "other@example.com")
    void requiresEmailVerificationWhenNaverEmailIsMissingOrDifferent(String email) {
        stubProof(SocialProvider.NAVER, email, false);
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);

        expectError(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN);
    }

    @Test
    void requiresEmailVerificationWhenProviderVerifiedADifferentEmail() {
        stubProof("other@example.com", true);
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);

        expectError(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN);
        verifyNoInteractions(verification);
    }

    @Test
    void rejectsDuplicateEmailEvenWhenProviderVerifiedIt() {
        stubProof(EMAIL, true);

        expectError(ErrorCode.EMAIL_ALREADY_USED);
        verifyNoInteractions(verification);
    }

    private void stubProof(String email, boolean verified) {
        stubProof(SocialProvider.GOOGLE, email, verified);
    }

    private void stubProof(SocialProvider provider, String email, boolean verified) {
        var proof = new SocialOAuthRedisRepository.SignupProof(provider,
                new SocialIdentity(SUBJECT, email, verified));
        when(proofs.getSignup(token)).thenReturn(proof);
    }

    private void expectError(ErrorCode expected) {
        assertThatThrownBy(() -> service.signup(token, command))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
    }
}
