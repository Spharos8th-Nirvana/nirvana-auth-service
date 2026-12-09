package com.nirvana.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.api.Test;

class SocialLoginApiDocumentationTest extends ApiDocumentationTestSupport {

    @Test
    void invalidBrowserChallengeReachesThePublicAuthorizeEndpoint() throws Exception {
        expectError(mvc.perform(get("/api/v1/auth/social/KAKAO/authorize").param("browserChallenge", "bad")),
                400, "INVALID_REQUEST");
    }

    @Test
    void callbackRejectsMissingBrowserVerifier() throws Exception {
        String body = """
                {"code":"oauth-code","state":"8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b"}
                """;
        expectError(submit("/api/v1/auth/social/NAVER/callback", body), 400, "VALIDATION_FAILED");
    }
}
