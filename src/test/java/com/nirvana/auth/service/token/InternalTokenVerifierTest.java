package com.nirvana.auth.service.token;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.nirvana.auth.config.InternalTokenProperties;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;

class InternalTokenVerifierTest {

    private final InternalTokenVerifier verifier =
            new InternalTokenVerifier(new InternalTokenProperties(TestInternalTokens.SECRET));

    @Test
    void acceptsConfiguredSecret() {
        assertThatCode(() -> verifier.verify(TestInternalTokens.SECRET)).doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingOrDifferentSecret() {
        assertInvalid(verifier, null);
        assertInvalid(verifier, "");
        assertInvalid(verifier, TestInternalTokens.SECRET + "x");
        assertInvalid(verifier, TestInternalTokens.SECRET.substring(1));
        assertInvalid(verifier, TestInternalTokens.SECRET.toUpperCase());
    }

    @Test
    void rejectsEverythingWhenSecretIsNotConfigured() {
        InternalTokenVerifier unconfigured = new InternalTokenVerifier(new InternalTokenProperties(" "));

        assertInvalid(unconfigured, " ");
        assertInvalid(unconfigured, TestInternalTokens.SECRET);
    }

    @Test
    void refusesToStartWithShortSecret() {
        String shortSecret = "a".repeat(InternalTokenVerifier.MIN_SECRET_LENGTH - 1);

        assertThatThrownBy(() -> new InternalTokenVerifier(new InternalTokenProperties(shortSecret)))
                .isInstanceOf(IllegalStateException.class);
    }

    private static void assertInvalid(InternalTokenVerifier target, String presented) {
        assertThatThrownBy(() -> target.verify(presented))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> org.assertj.core.api.Assertions.assertThat(exception.getErrorCode())
                                .isEqualTo(ErrorCode.INVALID_INTERNAL_TOKEN));
    }
}
