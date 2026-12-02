package com.nirvana.auth.support;

import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * 테스트용 내부 인증 공유 시크릿 (결정 34).
 */
public final class TestInternalTokens {

    public static final String SECRET = "test-internal-token-secret-0123456789";

    private TestInternalTokens() {
    }

    /** @SpringBootTest의 @DynamicPropertySource에서 호출한다. */
    public static void register(DynamicPropertyRegistry registry) {
        registry.add("auth.internal-token.secret", () -> SECRET);
    }
}
