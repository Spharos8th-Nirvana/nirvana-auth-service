package com.nirvana.auth.service.token;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nirvana.auth.config.JwtProperties;
import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.dto.token.IssuedAccessToken;

/**
 * RS256 Access Token 발급 (AUTH-30·32·40·41). 검증은 Gateway가 공개키로 한다.
 * 클레임: iss, sub(계정 UUID), accountType, jti, sid, type=access, iat, exp. 헤더에 kid.
 */
@Component
public class AccessTokenProvider {

    static final String ACCOUNT_TYPE = "accountType";
    static final String SESSION_ID = "sid";
    static final String TOKEN_TYPE = "type";
    static final String ACCESS = "access";

    private static final String PKCS8_HEADER = "-----BEGIN PRIVATE KEY-----";
    private static final String PKCS8_FOOTER = "-----END PRIVATE KEY-----";

    private final JwtProperties properties;
    private final JWSSigner signer;
    private final Clock clock;

    @Autowired
    public AccessTokenProvider(JwtProperties properties) {
        this(properties, Clock.systemUTC());
    }

    public AccessTokenProvider(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        this.signer = signer(properties.privateKey());
    }

    public IssuedAccessToken issue(String accountUuid, AccountType accountType, String sid) {
        Objects.requireNonNull(accountUuid, "accountUuid");
        Objects.requireNonNull(accountType, "accountType");
        Objects.requireNonNull(sid, "sid");

        // JWT 시각은 초 단위라 expiresAt과 exp가 같도록 초 미만을 버린다.
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());
        String jti = UUID.randomUUID().toString();

        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(properties.keyId())
                .type(JOSEObjectType.JWT)
                .build();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(properties.issuer())
                .subject(accountUuid)
                .jwtID(jti)
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .claim(ACCOUNT_TYPE, accountType.name())
                .claim(SESSION_ID, sid)
                .claim(TOKEN_TYPE, ACCESS)
                .build();

        SignedJWT jwt = new SignedJWT(header, claims);
        try {
            jwt.sign(signer);
        } catch (JOSEException exception) {
            throw new IllegalStateException("Access Token 서명에 실패했습니다.", exception);
        }
        return new IssuedAccessToken(jwt.serialize(), jti, issuedAt, expiresAt);
    }

    private static JWSSigner signer(String pem) {
        try {
            return new RSASSASigner(parsePrivateKey(pem));
        } catch (IllegalArgumentException exception) {
            // RSASSASigner는 2048비트 미만 키를 거부한다.
            throw new IllegalStateException("auth.jwt.private-key는 2048비트 이상 RSA 키여야 합니다.", exception);
        }
    }

    static RSAPrivateKey parsePrivateKey(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new IllegalStateException("auth.jwt.private-key가 비어 있습니다.");
        }
        // 한 줄짜리 env 파일에 넣은 경우를 위해 문자 그대로의 \n을 줄바꿈으로 바꾼다.
        String normalized = pem.replace("\\n", "\n").strip();
        if (!normalized.startsWith(PKCS8_HEADER) || !normalized.endsWith(PKCS8_FOOTER)) {
            throw new IllegalStateException(
                    "auth.jwt.private-key는 PKCS#8 PEM(-----BEGIN PRIVATE KEY-----)이어야 합니다.");
        }
        String body = normalized.substring(PKCS8_HEADER.length(), normalized.length() - PKCS8_FOOTER.length())
                .replaceAll("\\s", "");
        try {
            byte[] der = Base64.getDecoder().decode(body);
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (IllegalArgumentException | GeneralSecurityException | ClassCastException exception) {
            throw new IllegalStateException("auth.jwt.private-key를 RSA 개인키로 읽을 수 없습니다.", exception);
        }
    }
}
