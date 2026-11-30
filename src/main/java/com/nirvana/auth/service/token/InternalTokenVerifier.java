package com.nirvana.auth.service.token;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nirvana.auth.config.InternalTokenProperties;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;

/**
 * 서비스 간 내부 토큰(X-Internal-Token) 검증 (AUTH-36·100).
 * RS256 서명·kid, aud=이 서비스, iat·exp(최대 60초), jti를 확인한다. 어긋나면 401 INVALID_INTERNAL_TOKEN,
 * 서명은 맞지만 그 API를 부를 수 없는 iss면 403 FORBIDDEN이다.
 */
@Slf4j
@Component
public class InternalTokenVerifier {

    public static final String GATEWAY = "gateway";

    private static final Duration MAX_LIFETIME = Duration.ofSeconds(60);
    // 서비스 사이 시계 차이 허용 범위
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(5);
    private static final String PUBLIC_KEY_HEADER = "-----BEGIN PUBLIC KEY-----";
    private static final String PUBLIC_KEY_FOOTER = "-----END PUBLIC KEY-----";

    private final Map<String, SigningKey> keys;
    private final String audience;
    private final Clock clock;

    @Autowired
    public InternalTokenVerifier(InternalTokenProperties properties) {
        this(properties, Clock.systemUTC());
    }

    public InternalTokenVerifier(InternalTokenProperties properties, Clock clock) {
        this.audience = properties.audience();
        this.clock = clock;
        this.keys = signingKey(GATEWAY, properties.gatewayKeyId(), properties.gatewayPublicKey())
                .map(key -> Map.of(GATEWAY, key))
                .orElseGet(Map::of);
    }

    /**
     * @param allowedIssuers 이 API를 부를 수 있는 iss 목록
     * @return 검증한 클레임
     */
    public JWTClaimsSet verify(String token, List<String> allowedIssuers) {
        if (token == null || token.isBlank()) {
            throw invalid();
        }
        JWTClaimsSet claims;
        String issuer;
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            claims = jwt.getJWTClaimsSet();
            issuer = claims.getIssuer();
            SigningKey key = issuer == null ? null : keys.get(issuer);
            if (key == null
                    || !JWSAlgorithm.RS256.equals(jwt.getHeader().getAlgorithm())
                    || !key.id().equals(jwt.getHeader().getKeyID())
                    || !jwt.verify(key.verifier())) {
                throw invalid();
            }
        } catch (ParseException | JOSEException | IllegalStateException exception) {
            throw invalid();
        }
        if (!List.of(audience).equals(claims.getAudience()) || !withinLifetime(claims)
                || claims.getJWTID() == null || claims.getJWTID().isBlank()) {
            throw invalid();
        }
        if (!allowedIssuers.contains(issuer)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return claims;
    }

    private boolean withinLifetime(JWTClaimsSet claims) {
        if (claims.getIssueTime() == null || claims.getExpirationTime() == null) {
            return false;
        }
        Instant issuedAt = claims.getIssueTime().toInstant();
        Instant expiresAt = claims.getExpirationTime().toInstant();
        Instant now = clock.instant();
        return !issuedAt.isAfter(now.plus(CLOCK_SKEW))
                && expiresAt.plus(CLOCK_SKEW).isAfter(now)
                && expiresAt.isAfter(issuedAt)
                && !expiresAt.isAfter(issuedAt.plus(MAX_LIFETIME));
    }

    private static Optional<SigningKey> signingKey(String issuer, String keyId, String publicKey) {
        if (keyId == null || keyId.isBlank() || publicKey == null || publicKey.isBlank()) {
            log.warn("{} 내부 토큰 공개키(kid 포함)가 설정되지 않았습니다. 로그인이 필요한 API는 모두 401입니다.", issuer);
            return Optional.empty();
        }
        return Optional.of(new SigningKey(keyId, new RSASSAVerifier(parsePublicKey(issuer, publicKey))));
    }

    static RSAPublicKey parsePublicKey(String issuer, String pem) {
        String body = pem.replace("\\n", "\n")
                .replace(PUBLIC_KEY_HEADER, "")
                .replace(PUBLIC_KEY_FOOTER, "")
                .replaceAll("\\s", "");
        try {
            byte[] der = Base64.getDecoder().decode(body);
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (IllegalArgumentException | GeneralSecurityException | ClassCastException exception) {
            throw new IllegalStateException(issuer + " 내부 토큰 공개키를 RSA 공개키(X.509 PEM)로 읽을 수 없습니다.", exception);
        }
    }

    private static BusinessException invalid() {
        return new BusinessException(ErrorCode.INVALID_INTERNAL_TOKEN);
    }

    private record SigningKey(String id, RSASSAVerifier verifier) {
    }
}
