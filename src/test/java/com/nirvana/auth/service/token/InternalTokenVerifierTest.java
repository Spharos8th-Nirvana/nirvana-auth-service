package com.nirvana.auth.service.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nirvana.auth.config.InternalTokenProperties;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;
import com.nirvana.auth.support.TestJwtKeys;

class InternalTokenVerifierTest {

    private static final Instant NOW = Instant.parse("2026-11-30T03:00:00Z");
    private static final String USER = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";
    private static final List<String> GATEWAY_ONLY = List.of(InternalTokenVerifier.GATEWAY);

    private final InternalTokenVerifier verifier = new InternalTokenVerifier(
            new InternalTokenProperties("auth-service", TestInternalTokens.KEY_ID, TestInternalTokens.publicKeyPem()),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void acceptsGatewayToken() {
        JWTClaimsSet claims = verifier.verify(sign(base()), GATEWAY_ONLY);

        assertThat(claims.getSubject()).isEqualTo(USER);
        assertThat(claims.getClaim("accountType")).isEqualTo("USER");
    }

    @Test
    void rejectsMissingOrMalformedToken() {
        assertInvalid(null);
        assertInvalid(" ");
        assertInvalid("not-a-jwt");
    }

    @Test
    void rejectsWrongKeyOrUnknownKid() {
        var otherKey = TestJwtKeys.generate(2048).getPrivate();
        assertInvalid(TestInternalTokens.sign(otherKey, TestInternalTokens.KEY_ID, base().build()));
        assertInvalid(TestInternalTokens.sign(otherKey, "unknown-kid", base().build()));
    }

    @Test
    void rejectsUnregisteredIssuerAndWrongAudience() {
        assertInvalid(sign(base().issuer("member-service")));
        assertInvalid(sign(base().audience("member-service")));
    }

    @Test
    void rejectsExpiredFutureOrTooLongToken() {
        assertInvalid(sign(TestInternalTokens.claims(USER, "USER", NOW.minusSeconds(120))));
        assertInvalid(sign(TestInternalTokens.claims(USER, "USER", NOW.plusSeconds(30))));
        assertInvalid(sign(base().expirationTime(Date.from(NOW.plusSeconds(61)))));
        assertInvalid(sign(base().jwtID(null)));
    }

    @Test
    void toleratesSmallClockSkew() {
        assertThat(verifier.verify(sign(TestInternalTokens.claims(USER, "USER", NOW.plusSeconds(3))), GATEWAY_ONLY))
                .isNotNull();
    }

    @Test
    void forbidsValidIssuerNotAllowedForApi() {
        assertThatThrownBy(() -> verifier.verify(sign(base()), List.of("member-service")))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void rejectsEverythingWhenGatewayKeyIsNotConfigured() {
        var unconfigured = new InternalTokenVerifier(new InternalTokenProperties("auth-service", "", ""),
                Clock.fixed(NOW, ZoneOffset.UTC));

        assertThatThrownBy(() -> unconfigured.verify(sign(base()), GATEWAY_ONLY))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_INTERNAL_TOKEN));
    }

    @Test
    void failsFastOnUnreadablePublicKey() {
        assertThatThrownBy(() -> new InternalTokenVerifier(
                new InternalTokenProperties("auth-service", "kid", "-----BEGIN PUBLIC KEY-----\nbroken\n-----END PUBLIC KEY-----")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("X.509");
    }

    private static JWTClaimsSet.Builder base() {
        return TestInternalTokens.claims(USER, "USER", NOW);
    }

    private static String sign(JWTClaimsSet.Builder claims) {
        return TestInternalTokens.sign(claims.build());
    }

    private void assertInvalid(String token) {
        assertThatThrownBy(() -> verifier.verify(token, GATEWAY_ONLY))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_INTERNAL_TOKEN));
    }
}
