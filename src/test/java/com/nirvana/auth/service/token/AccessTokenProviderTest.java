package com.nirvana.auth.service.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import com.nirvana.auth.config.JwtConfiguration;
import com.nirvana.auth.config.JwtProperties;
import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.dto.token.IssuedAccessToken;
import com.nirvana.auth.support.TestJwtKeys;

class AccessTokenProviderTest {

    private static final String ACCOUNT_UUID = "74497355-d7cb-494f-8220-e9eb186c1e8c";
    private static final String SID = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";
    private static final Instant NOW = Instant.parse("2026-11-30T05:00:00.789Z");

    private final AccessTokenProvider provider = new AccessTokenProvider(
            properties(TestJwtKeys.privateKeyPem()), Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void issuesRs256TokenThatGatewayCanVerifyWithPublicKey() throws Exception {
        IssuedAccessToken issued = provider.issue(ACCOUNT_UUID, AccountType.USER, SID);

        SignedJWT jwt = SignedJWT.parse(issued.value());
        assertThat(jwt.verify(new RSASSAVerifier(TestJwtKeys.publicKey()))).isTrue();
        assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
        assertThat(jwt.getHeader().getKeyID()).isEqualTo(TestJwtKeys.KEY_ID);
        assertThat(jwt.getHeader().getType()).isEqualTo(JOSEObjectType.JWT);

        var claims = jwt.getJWTClaimsSet();
        assertThat(claims.getIssuer()).isEqualTo("auth-service");
        assertThat(claims.getSubject()).isEqualTo(ACCOUNT_UUID);
        assertThat(claims.getStringClaim("accountType")).isEqualTo("USER");
        assertThat(claims.getStringClaim("sid")).isEqualTo(SID);
        assertThat(claims.getStringClaim("type")).isEqualTo("access");
        assertThat(claims.getJWTID()).isEqualTo(issued.jti());
    }

    @Test
    void expiresFifteenMinutesAfterIssueInWholeSeconds() throws Exception {
        IssuedAccessToken issued = provider.issue(ACCOUNT_UUID, AccountType.OPERATOR, SID);

        var claims = SignedJWT.parse(issued.value()).getJWTClaimsSet();
        Instant issuedAt = Instant.parse("2026-11-30T05:00:00Z");
        assertThat(claims.getIssueTime()).isEqualTo(Date.from(issuedAt));
        assertThat(claims.getExpirationTime()).isEqualTo(Date.from(issuedAt.plus(Duration.ofMinutes(15))));
        assertThat(issued.expiresAt()).isEqualTo(issuedAt.plus(Duration.ofMinutes(15)));
    }

    @Test
    void givesEachTokenADistinctJti() {
        String first = provider.issue(ACCOUNT_UUID, AccountType.USER, SID).jti();
        String second = provider.issue(ACCOUNT_UUID, AccountType.USER, SID).jti();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void acceptsSingleLineKeyWithEscapedNewlines() {
        String singleLine = TestJwtKeys.privateKeyPem().replace("\n", "\\n");

        assertThat(new AccessTokenProvider(properties(singleLine)).issue(ACCOUNT_UUID, AccountType.ADMIN, SID).value())
                .isNotBlank();
    }

    @Test
    void rejectsMissingMalformedOrWeakKeys() {
        assertThatThrownBy(() -> new AccessTokenProvider(properties(" ")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("비어 있습니다");
        assertThatThrownBy(() -> new AccessTokenProvider(properties("-----BEGIN RSA PRIVATE KEY-----\nabc\n-----END RSA PRIVATE KEY-----")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("PKCS#8");
        assertThatThrownBy(() -> new AccessTokenProvider(properties("-----BEGIN PRIVATE KEY-----\n!!!\n-----END PRIVATE KEY-----")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("읽을 수 없습니다");
        assertThatThrownBy(() -> new AccessTokenProvider(properties(TestJwtKeys.toPem(TestJwtKeys.generate(1024)))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("2048");
    }

    @Test
    void failsStartupWhenSigningKeyIsNotConfigured() {
        new ApplicationContextRunner()
                .withUserConfiguration(JwtConfiguration.class, AccessTokenProvider.class)
                .withPropertyValues("auth.jwt.issuer=auth-service", "auth.jwt.access-token-ttl=15m",
                        "auth.session.refresh-token-ttl=14d", "auth.session.max-lifetime=30d")
                .run(context -> assertThat(context).hasFailed());
    }

    private static JwtProperties properties(String privateKey) {
        return new JwtProperties("auth-service", TestJwtKeys.KEY_ID, privateKey, Duration.ofMinutes(15));
    }
}
