package com.nirvana.auth.support;

import java.security.KeyPair;
import java.security.PrivateKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import org.springframework.test.context.DynamicPropertyRegistry;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * 테스트용 Gateway 내부 토큰 서명기. 실행마다 키 쌍을 만든다.
 */
public final class TestInternalTokens {

    public static final String KEY_ID = "gateway-test";
    public static final String AUDIENCE = "auth-service";
    private static final KeyPair KEY_PAIR = TestJwtKeys.generate(2048);

    private TestInternalTokens() {
    }

    public static String publicKeyPem() {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(KEY_PAIR.getPublic().getEncoded());
        return "-----BEGIN PUBLIC KEY-----\n" + body + "\n-----END PUBLIC KEY-----\n";
    }

    /** Gateway가 지금 USER에게 발급한 것과 같은 정상 토큰. */
    public static String gateway(String userUuid, String accountType) {
        Instant now = Instant.now();
        return sign(KEY_PAIR.getPrivate(), KEY_ID, claims(userUuid, accountType, now).build());
    }

    public static JWTClaimsSet.Builder claims(String subject, String accountType, Instant issuedAt) {
        return new JWTClaimsSet.Builder()
                .issuer("gateway")
                .audience(AUDIENCE)
                .subject(subject)
                .claim("accountType", accountType)
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plusSeconds(60)));
    }

    public static String sign(JWTClaimsSet claims) {
        return sign(KEY_PAIR.getPrivate(), KEY_ID, claims);
    }

    public static String sign(PrivateKey key, String keyId, JWTClaimsSet claims) {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(keyId).build(), claims);
        try {
            jwt.sign(new RSASSASigner(key));
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
        return jwt.serialize();
    }

    /** @SpringBootTest의 @DynamicPropertySource에서 호출한다. */
    public static void register(DynamicPropertyRegistry registry) {
        registry.add("auth.internal-token.gateway-key-id", () -> KEY_ID);
        registry.add("auth.internal-token.gateway-public-key", TestInternalTokens::publicKeyPem);
    }
}
