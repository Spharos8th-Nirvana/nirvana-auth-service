package com.nirvana.auth.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

import com.nirvana.auth.client.SocialOAuthClient;
import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.dto.login.LoginResponse;
import com.nirvana.auth.dto.social.SocialCallbackRequest;
import com.nirvana.auth.dto.social.SocialSignupChallenge;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.SocialOAuthRedisRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SocialLoginService {

    private final SocialOAuthClient client;
    private final SocialOAuthRedisRepository proofs;
    private final LoginService login;

    public URI authorize(SocialProvider provider, String browserChallenge) {
        UUID state = UUID.randomUUID();
        URI redirect = client.authorizationUri(provider, state.toString());
        proofs.saveState(provider, state, browserChallenge);
        return redirect;
    }

    public Object callback(SocialProvider provider, SocialCallbackRequest request) {
        if (!proofs.consumeState(provider, request.state(), digest(request.browserVerifier()))) {
            throw new BusinessException(ErrorCode.SOCIAL_AUTH_FAILED);
        }
        var identity = client.authenticate(provider, request.code(), request.state().toString());
        var existing = login.loginWithSocialIdentity(provider, identity.subject());
        if (existing.isPresent()) {
            return LoginResponse.from(existing.get());
        }
        return new SocialSignupChallenge(proofs.saveSignup(provider, identity), identity.email());
    }

    private static String digest(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
