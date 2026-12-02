package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;

class PasswordApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String PATH = "/api/v1/auth/me/password";
    private static final String USER = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";
    private static final String SID = "3f0c2b9e-1d4a-4c6b-8e7f-5a2b1c0d9e8f";
    private static final String VALID = """
            {"currentPassword":"Current1!","newPassword":"NewPass1!","newPasswordConfirmation":"NewPass1!"}""";

    @Test
    void documentsChange() throws Exception {
        authenticated(change(VALID), SID).andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andDo(document("auth/me/password/no-content"));

        verify(passwords).change(USER, SID, "Current1!", "NewPass1!");
    }

    @Test
    void documentsPasswordMismatch() throws Exception {
        doThrow(new BusinessException(ErrorCode.PASSWORD_MISMATCH))
                .when(passwords).change(USER, SID, "Current1!", "NewPass1!");

        expectError(authenticated(change(VALID), SID), 400, "PASSWORD_MISMATCH")
                .andDo(document("auth/me/password/password-mismatch"));
    }

    @Test
    void documentsPolicyViolation() throws Exception {
        String body = """
                {"currentPassword":"Current1!","newPassword":"short","newPasswordConfirmation":"other"}""";

        expectError(authenticated(change(body), SID), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[*].field",
                        Matchers.hasItems("newPassword", "newPasswordConfirmation")))
                .andDo(document("auth/me/password/validation-failed"));
        verifyNotCalled();
    }

    @Test
    void rejectsBlankFields() throws Exception {
        expectError(authenticated(change("{}"), SID), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[*].field",
                        Matchers.hasItems("currentPassword", "newPassword", "newPasswordConfirmation")));
        verifyNotCalled();
    }

    @Test
    void documentsSocialOnlyAccount() throws Exception {
        doThrow(new BusinessException(ErrorCode.FORBIDDEN))
                .when(passwords).change(USER, SID, "Current1!", "NewPass1!");

        expectError(authenticated(change(VALID), SID), 403, "FORBIDDEN")
                .andDo(document("auth/me/password/forbidden"));
    }

    @Test
    void passesNullSessionWhenHeaderIsMissingOrMalformed() throws Exception {
        doThrow(new BusinessException(ErrorCode.UNAUTHORIZED))
                .when(passwords).change(anyString(), isNull(), anyString(), anyString());

        expectError(authenticated(change(VALID), null), 401, "UNAUTHORIZED")
                .andDo(document("auth/me/password/unauthorized"));
        expectError(authenticated(change(VALID), "not-a-uuid"), 401, "UNAUTHORIZED");
    }

    @Test
    void rejectsRequestWithoutGateway() throws Exception {
        expectError(mvc.perform(change(VALID)), 401, "INVALID_INTERNAL_TOKEN");
        verifyNotCalled();
    }

    @Test
    void hidesAuthenticatedUserFromInterfaceDocumentation() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + PATH + "'].put.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['" + PATH + "'].put.requestBody").exists());
    }

    private void verifyNotCalled() {
        verify(passwords, never()).change(any(), any(), any(), any());
    }

    private static MockHttpServletRequestBuilder change(String body) {
        return put(PATH).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions authenticated(MockHttpServletRequestBuilder request, String sessionId) throws Exception {
        request.header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", USER)
                .header("X-Account-Type", "USER");
        if (sessionId != null) {
            request.header("X-Session-Id", sessionId);
        }
        return mvc.perform(request);
    }
}
