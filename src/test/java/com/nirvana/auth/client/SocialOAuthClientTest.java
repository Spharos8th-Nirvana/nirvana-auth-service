package com.nirvana.auth.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.nirvana.auth.domain.SocialProvider;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

class SocialOAuthClientTest {

    private final MockEnvironment environment = new MockEnvironment();
    private final SocialOAuthClient client = new SocialOAuthClient(environment);

    @Test
    void kakaoAuthorizationAlwaysAsksForLogin() {
        var params = authorizationParams(SocialProvider.KAKAO);

        assertThat(params.getFirst("prompt")).isEqualTo("login");
        assertCommonParams(params, SocialProvider.KAKAO);
        assertThat(params).doesNotContainKey("scope");
    }

    @Test
    void naverAuthorizationAlwaysAsksForReauthentication() {
        var params = authorizationParams(SocialProvider.NAVER);

        assertThat(params.getFirst("auth_type")).isEqualTo("reauthenticate");
        assertCommonParams(params, SocialProvider.NAVER);
        assertThat(params).doesNotContainKey("prompt");
    }

    @Test
    void googleAuthorizationAlwaysShowsAccountChooser() {
        var params = authorizationParams(SocialProvider.GOOGLE);

        assertThat(params.getFirst("prompt")).isEqualTo("select_account");
        assertThat(params.getFirst("scope")).isEqualTo("openid%20email");
        assertCommonParams(params, SocialProvider.GOOGLE);
    }

    private MultiValueMap<String, String> authorizationParams(SocialProvider provider) {
        String prefix = "auth.social." + provider.name().toLowerCase(Locale.ROOT) + ".";
        environment.setProperty(prefix + "client-id", "client-" + provider);
        environment.setProperty(prefix + "client-secret", "secret");
        environment.setProperty(prefix + "redirect-uri", "https://front.test/callback");
        var uri = client.authorizationUri(provider, "state-1");
        return UriComponentsBuilder.fromUri(uri).build().getQueryParams();
    }

    private static void assertCommonParams(MultiValueMap<String, String> params, SocialProvider provider) {
        assertThat(params.getFirst("response_type")).isEqualTo("code");
        assertThat(params.getFirst("client_id")).isEqualTo("client-" + provider);
        assertThat(params.getFirst("redirect_uri")).isEqualTo("https%3A%2F%2Ffront.test%2Fcallback");
        assertThat(params.getFirst("state")).isEqualTo("state-1");
    }
}
