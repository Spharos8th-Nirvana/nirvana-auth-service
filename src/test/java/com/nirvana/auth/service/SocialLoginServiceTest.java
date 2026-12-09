package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import com.nirvana.auth.client.SocialOAuthClient;
import com.nirvana.auth.domain.SocialIdentity;
import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.dto.social.SocialCallbackRequest;
import com.nirvana.auth.dto.social.SocialSignupChallenge;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.SocialOAuthRedisRepository;
import org.junit.jupiter.api.Test;

class SocialLoginServiceTest {

    private final SocialOAuthClient provider = mock(SocialOAuthClient.class);
    private final SocialOAuthRedisRepository proofs = mock(SocialOAuthRedisRepository.class);
    private final LoginService login = mock(LoginService.class);
    private final SocialLoginService service = new SocialLoginService(provider, proofs, login);

    @Test
    void rejectsCallbackWhenStateHasAlreadyBeenUsedOrBelongsToAnotherBrowser() {
        var request = new SocialCallbackRequest("oauth-code", UUID.randomUUID(), "ab".repeat(32));
        assertThatThrownBy(() -> service.callback(SocialProvider.KAKAO, request))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.SOCIAL_AUTH_FAILED));
        verifyNoInteractions(provider, login);
    }

    @Test
    void returnsSignupProofForUnlinkedIdentityWithoutLookingUpAnEmail() throws Exception {
        var request = new SocialCallbackRequest("oauth-code", UUID.randomUUID(), "ab".repeat(32));
        var challenge = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(request.browserVerifier().getBytes(StandardCharsets.US_ASCII)));
        var identity = new SocialIdentity("google-subject", "member@example.com", true);
        var token = UUID.randomUUID();
        when(proofs.consumeState(SocialProvider.GOOGLE, request.state(), challenge)).thenReturn(true);
        when(provider.authenticate(SocialProvider.GOOGLE, request.code(), request.state().toString()))
                .thenReturn(identity);
        when(login.loginWithSocialIdentity(SocialProvider.GOOGLE, identity.subject())).thenReturn(Optional.empty());
        when(proofs.saveSignup(SocialProvider.GOOGLE, identity)).thenReturn(token);

        assertThat(service.callback(SocialProvider.GOOGLE, request))
                .isEqualTo(new SocialSignupChallenge(token, identity.email()));
    }
}
