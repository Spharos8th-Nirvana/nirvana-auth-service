package com.nirvana.auth.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.support.TestInternalTokens;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class EmailChangeApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String ME = "/api/v1/auth/me";
    private static final String USER = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";
    private static final String SID = "2270634b-fe55-4c8c-9c43-0ba06b5fa678";
    private static final String EMAIL = "new@example.invalid";
    private static final UUID TOKEN = UUID.fromString("5d10cc43-af8e-4073-9c64-cc10713b7606");

    @Test
    void sendsCodeForAuthenticatedMember() throws Exception {
        mvc.perform(asUser(post(ME + "/email-verification/send")).content(
                """
                {"email":"new@example.invalid"}
                """))
                .andExpect(status().isNoContent())
                .andDo(document("auth/me/email/send"));
        verify(emailChange).sendCode(USER, EMAIL);
    }

    @Test
    void returnsTokenForVerifiedCode() throws Exception {
        when(emailChange.verifyCode(USER, EMAIL, "123456")).thenReturn(TOKEN);

        mvc.perform(asUser(post(ME + "/email-verification/verify")).content(
                """
                {"email":"new@example.invalid","code":"123456"}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationToken").value(TOKEN.toString()))
                .andDo(document("auth/me/email/verify"));
    }

    @Test
    void changesEmailUsingCurrentSession() throws Exception {
        when(emailChange.change(USER, SID, EMAIL, TOKEN)).thenReturn(EMAIL);

        mvc.perform(asUser(patch(ME + "/email")).content("""
                {"email":"new@example.invalid","verificationToken":"%s"}
                """.formatted(TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andDo(document("auth/me/email/changed"));
    }

    @Test
    void requiresVerificationToken() throws Exception {
        expectError(mvc.perform(asUser(patch(ME + "/email")).content("""
                {"email":"new@example.invalid"}
                """)), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("verificationToken"));

        verifyNoInteractions(emailChange);
    }

    private static MockHttpServletRequestBuilder asUser(MockHttpServletRequestBuilder request) {
        return request.contentType(MediaType.APPLICATION_JSON)
                .header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", USER)
                .header("X-Account-Type", "USER")
                .header("X-Session-Id", SID);
    }
}
