package com.nirvana.auth.service.token;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RefreshTokenGeneratorTest {

    private static final String SID = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";
    private final RefreshTokenGenerator generator = new RefreshTokenGenerator();

    @Test
    void generatesUniqueTokensCarryingTheSid() {
        String first = generator.generate(SID);
        String second = generator.generate(SID);

        assertThat(first).startsWith(SID + ".").hasSize(SID.length() + 1 + 43).isNotEqualTo(second);
        assertThat(generator.sidOf(first)).contains(SID);
    }

    @Test
    void rejectsMalformedTokens() {
        assertThat(generator.sidOf(null)).isEmpty();
        assertThat(generator.sidOf("")).isEmpty();
        assertThat(generator.sidOf("not-a-token")).isEmpty();
        assertThat(generator.sidOf(SID + ".short")).isEmpty();
        assertThat(generator.sidOf("eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ4In0.sig")).isEmpty();
    }

    @Test
    void hashesDeterministicallyWithoutExposingTheToken() {
        String token = generator.generate(SID);

        assertThat(generator.hash(token)).isEqualTo(generator.hash(token)).hasSize(64).doesNotContain(SID);
        assertThat(generator.hash(token)).isNotEqualTo(generator.hash(generator.generate(SID)));
    }
}
