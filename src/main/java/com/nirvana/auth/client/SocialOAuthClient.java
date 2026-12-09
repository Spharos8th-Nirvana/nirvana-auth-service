package com.nirvana.auth.client;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;

import com.nirvana.auth.domain.SocialIdentity;
import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

@Component
public class SocialOAuthClient {

    private final Environment environment;
    private final RestClient client;

    public SocialOAuthClient(Environment environment) {
        this.environment = environment;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    public URI authorizationUri(SocialProvider provider, String state) {
        var settings = settings(provider);
        var uri = UriComponentsBuilder.fromUriString(settings.endpoints().authorize())
                .queryParam("response_type", "code")
                .queryParam("client_id", "{clientId}")
                .queryParam("redirect_uri", "{redirectUri}")
                .queryParam("state", "{state}");
        // 제공자 세션이 남아 있어도 로그인(구글은 계정 선택) 화면을 매번 띄운다.
        switch (provider) {
            case KAKAO -> uri.queryParam("prompt", "login");
            case NAVER -> uri.queryParam("auth_type", "reauthenticate");
            case GOOGLE -> uri.queryParam("scope", "{scope}").queryParam("prompt", "select_account");
        }
        return uri.encode().buildAndExpand(Map.of("clientId", settings.clientId(),
                "redirectUri", settings.redirectUri(), "state", state, "scope", "openid email")).toUri();
    }

    public SocialIdentity authenticate(SocialProvider provider, String code, String state) {
        var settings = settings(provider);
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", settings.clientId());
        form.add("client_secret", settings.clientSecret());
        form.add("code", code);
        if (provider == SocialProvider.NAVER) {
            form.add("state", state);
        } else {
            form.add("redirect_uri", settings.redirectUri());
        }
        try {
            var token = client.post().uri(settings.endpoints().token())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(JsonNode.class);
            String accessToken = token == null ? null : token.path("access_token").asString(null);
            if (accessToken == null || accessToken.isBlank()) {
                throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
            }
            var profile = client.get().uri(settings.endpoints().profile())
                    .headers(headers -> headers.setBearerAuth(accessToken)).retrieve().body(JsonNode.class);
            if (profile == null) {
                throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
            }
            return identity(provider, profile);
        } catch (ResourceAccessException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        } catch (RestClientResponseException exception) {
            throw new BusinessException(exception.getStatusCode().is5xxServerError()
                    ? ErrorCode.SERVICE_UNAVAILABLE : ErrorCode.SOCIAL_AUTH_FAILED);
        } catch (RestClientException exception) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
    }

    private static SocialIdentity identity(SocialProvider provider, JsonNode profile) {
        JsonNode attributes = switch (provider) {
            case KAKAO -> profile.path("kakao_account");
            case NAVER -> profile.path("response");
            case GOOGLE -> profile;
        };
        String subject = switch (provider) {
            case KAKAO -> profile.path("id").asString(null);
            case NAVER -> "00".equals(profile.path("resultcode").asString()) ? attributes.path("id").asString(null) : null;
            case GOOGLE -> profile.path("sub").asString(null);
        };
        if (subject == null || subject.isBlank() || subject.length() > 255) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        boolean verified = switch (provider) {
            case KAKAO -> attributes.path("is_email_verified").asBoolean()
                    && attributes.path("is_email_valid").asBoolean();
            case NAVER -> false;
            case GOOGLE -> attributes.path("email_verified").asBoolean();
        };
        String email = attributes.path("email").asString(null);
        return new SocialIdentity(subject, email, verified && email != null && !email.isBlank());
    }

    private Settings settings(SocialProvider provider) {
        String prefix = "auth.social." + provider.name().toLowerCase(Locale.ROOT) + ".";
        String id = environment.getProperty(prefix + "client-id", "");
        String secret = environment.getProperty(prefix + "client-secret", "");
        String redirect = environment.getProperty(prefix + "redirect-uri", "");
        if (id.isBlank() || secret.isBlank() || redirect.isBlank()) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
        Endpoints endpoints = switch (provider) {
            case KAKAO -> new Endpoints("https://kauth.kakao.com/oauth/authorize",
                    "https://kauth.kakao.com/oauth/token", "https://kapi.kakao.com/v2/user/me");
            case NAVER -> new Endpoints("https://nid.naver.com/oauth2.0/authorize",
                    "https://nid.naver.com/oauth2.0/token", "https://openapi.naver.com/v1/nid/me");
            case GOOGLE -> new Endpoints("https://accounts.google.com/o/oauth2/v2/auth",
                    "https://oauth2.googleapis.com/token", "https://openidconnect.googleapis.com/v1/userinfo");
        };
        return new Settings(id, secret, redirect, endpoints);
    }

    private record Settings(String clientId, String clientSecret, String redirectUri, Endpoints endpoints) {}

    private record Endpoints(String authorize, String token, String profile) {}
}
