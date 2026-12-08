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

class OperatorEmailChangeApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String ME = "/api/v1/auth/operators/me";
    private static final String OPERATOR = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";
    private static final String SID = "2270634b-fe55-4c8c-9c43-0ba06b5fa678";
    private static final String EMAIL = "new@example.invalid";
    private static final UUID TOKEN = UUID.fromString("5d10cc43-af8e-4073-9c64-cc10713b7606");

    @Test
    void sendsCodeForAuthenticatedOperator() throws Exception {
        mvc.perform(asOperator(post(ME + "/email-verification/send")).content(
                """
                {"email":"new@example.invalid"}
                """))
                .andExpect(status().isNoContent())
                .andDo(document("auth/operators/me/email/send"));
        verify(operatorEmailChange).sendCode(OPERATOR, EMAIL);
    }

    @Test
    void returnsTokenForVerifiedCode() throws Exception {
        when(operatorEmailChange.verifyCode(OPERATOR, EMAIL, "123456")).thenReturn(TOKEN);

        mvc.perform(asOperator(post(ME + "/email-verification/verify")).content(
                """
                {"email":"new@example.invalid","code":"123456"}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationToken").value(TOKEN.toString()))
                .andDo(document("auth/operators/me/email/verify"));
    }

    @Test
    void changesEmailUsingCurrentSession() throws Exception {
        when(operatorEmailChange.change(OPERATOR, SID, EMAIL, TOKEN)).thenReturn(EMAIL);

        mvc.perform(asOperator(patch(ME + "/email")).content("""
                {"email":"new@example.invalid","verificationToken":"%s"}
                """.formatted(TOKEN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andDo(document("auth/operators/me/email/changed"));
    }

    @Test
    void requiresVerificationToken() throws Exception {
        expectError(mvc.perform(asOperator(patch(ME + "/email")).content("""
                {"email":"new@example.invalid"}
                """)), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("verificationToken"));

        verifyNoInteractions(operatorEmailChange);
    }

    @Test
    void rejectsUserAccounts() throws Exception {
        expectError(mvc.perform(post(ME + "/email-verification/send").contentType(MediaType.APPLICATION_JSON)
                .header("X-Internal-Token", TestInternalTokens.SECRET).header("X-User-Id", OPERATOR)
                .header("X-Account-Type", "USER").content("""
                {"email":"new@example.invalid"}
                """)), 403, "FORBIDDEN");

        verifyNoInteractions(operatorEmailChange);
    }

    private static MockHttpServletRequestBuilder asOperator(MockHttpServletRequestBuilder request) {
        return request.contentType(MediaType.APPLICATION_JSON)
                .header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", OPERATOR)
                .header("X-Account-Type", "OPERATOR")
                .header("X-Session-Id", SID);
    }
}
