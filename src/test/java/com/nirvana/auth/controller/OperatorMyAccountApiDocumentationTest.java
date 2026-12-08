package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.dto.operator.MyOperatorAccountResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class OperatorMyAccountApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String ME = "/api/v1/auth/operators/me";
    private static final String PASSWORD = "/api/v1/auth/operators/me/password";
    private static final String NAME = "/api/v1/auth/operators/me/name";
    private static final String OPERATOR = "8c1f2a3b-4d5e-4f60-9a7b-8c9d0e1f2a3b";
    private static final String SID = "3f0c2b9e-1d4a-4c6b-8e7f-5a2b1c0d9e8f";
    private static final String VALID = """
            {"currentPassword":"Current1!","newPassword":"NewPass1!","newPasswordConfirmation":"NewPass1!"}""";

    @Test
    void documentsMyAccount() throws Exception {
        when(operatorAccounts.getMyAccount(OPERATOR))
                .thenReturn(new MyOperatorAccountResponse(OPERATOR, "staff@example.com", "김직원", "ACTIVE"));

        authenticated(get(ME), "OPERATOR", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.operatorUuid").value(OPERATOR))
                .andExpect(jsonPath("$.data.email").value("staff@example.com"))
                .andExpect(jsonPath("$.data.name").value("김직원"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andDo(document("auth/operators/me/succeeded"));
    }

    @Test
    void documentsNameChange() throws Exception {
        when(operatorAccounts.changeName(OPERATOR, " 이운영 ")).thenReturn("이운영");

        authenticated(rename(" 이운영 "), "OPERATOR", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("이운영"))
                .andDo(document("auth/operators/me/name/succeeded"));
    }

    @Test
    void documentsInvalidName() throws Exception {
        expectError(authenticated(rename("김직원1"), "OPERATOR", null), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[*].field", Matchers.hasItem("name")))
                .andDo(document("auth/operators/me/name/validation-failed"));
        expectError(authenticated(rename("   "), "OPERATOR", null), 400, "VALIDATION_FAILED");
        expectError(authenticated(rename("가".repeat(101)), "OPERATOR", null), 400, "VALIDATION_FAILED");
        verify(operatorAccounts, never()).changeName(anyString(), anyString());
    }

    @Test
    void documentsNameChangeForNonOperator() throws Exception {
        expectError(authenticated(rename("이운영"), "USER", null), 403, "FORBIDDEN")
                .andDo(document("auth/operators/me/name/forbidden"));
        verify(operatorAccounts, never()).changeName(anyString(), anyString());
    }

    @Test
    void documentsNameChangeForMissingAccount() throws Exception {
        when(operatorAccounts.changeName(OPERATOR, "이운영")).thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        expectError(authenticated(rename("이운영"), "OPERATOR", null), 401, "UNAUTHORIZED")
                .andDo(document("auth/operators/me/name/unauthorized"));
    }

    @Test
    void documentsMyAccountForNonOperator() throws Exception {
        expectError(authenticated(get(ME), "USER", null), 403, "FORBIDDEN")
                .andDo(document("auth/operators/me/forbidden"));
        verify(operatorAccounts, never()).getMyAccount(anyString());
    }

    @Test
    void documentsMissingAccount() throws Exception {
        when(operatorAccounts.getMyAccount(OPERATOR)).thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        expectError(authenticated(get(ME), "OPERATOR", null), 401, "UNAUTHORIZED")
                .andDo(document("auth/operators/me/unauthorized"));
    }

    @Test
    void rejectsMyAccountWithoutGateway() throws Exception {
        expectError(mvc.perform(get(ME)), 401, "UNAUTHORIZED");
        verify(operatorAccounts, never()).getMyAccount(anyString());
    }

    @Test
    void userMyAccountStaysUserOnly() throws Exception {
        expectError(authenticated(get("/api/v1/auth/me"), "OPERATOR", null), 403, "FORBIDDEN");
        expectError(authenticated(change("/api/v1/auth/me/password", VALID), "OPERATOR", SID), 403, "FORBIDDEN");
    }

    @Test
    void documentsPasswordChange() throws Exception {
        authenticated(change(PASSWORD, VALID), "OPERATOR", SID).andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andDo(document("auth/operators/me/password/no-content"));

        verify(operatorAccounts).changePassword(OPERATOR, SID, "Current1!", "NewPass1!");
    }

    @Test
    void documentsPasswordMismatch() throws Exception {
        doThrow(new BusinessException(ErrorCode.PASSWORD_MISMATCH))
                .when(operatorAccounts).changePassword(OPERATOR, SID, "Current1!", "NewPass1!");

        expectError(authenticated(change(PASSWORD, VALID), "OPERATOR", SID), 400, "PASSWORD_MISMATCH")
                .andDo(document("auth/operators/me/password/password-mismatch"));
    }

    @Test
    void documentsPasswordPolicyViolation() throws Exception {
        String body = """
                {"currentPassword":"Current1!","newPassword":"short","newPasswordConfirmation":"other"}""";

        expectError(authenticated(change(PASSWORD, body), "OPERATOR", SID), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[*].field",
                        Matchers.hasItems("newPassword", "newPasswordConfirmation")))
                .andDo(document("auth/operators/me/password/validation-failed"));
        verifyPasswordNotChanged();
    }

    @Test
    void documentsPasswordChangeForNonOperator() throws Exception {
        expectError(authenticated(change(PASSWORD, VALID), "USER", SID), 403, "FORBIDDEN")
                .andDo(document("auth/operators/me/password/forbidden"));
        verifyPasswordNotChanged();
    }

    @Test
    void passesNullSessionWhenHeaderIsMissing() throws Exception {
        doThrow(new BusinessException(ErrorCode.UNAUTHORIZED))
                .when(operatorAccounts).changePassword(anyString(), isNull(), anyString(), anyString());

        expectError(authenticated(change(PASSWORD, VALID), "OPERATOR", null), 401, "UNAUTHORIZED")
                .andDo(document("auth/operators/me/password/unauthorized"));
    }

    @Test
    void hidesAuthenticatedOperatorFromInterfaceDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + ME + "'].get.responses['200'].content['application/json']").exists())
                .andExpect(jsonPath("$.paths['" + ME + "'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['" + PASSWORD + "'].put.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['" + PASSWORD + "'].put.requestBody").exists());
    }

    private void verifyPasswordNotChanged() {
        verify(operatorAccounts, never()).changePassword(any(), any(), any(), any());
    }

    private static MockHttpServletRequestBuilder rename(String name) {
        return patch(NAME).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name + "\"}");
    }

    private static MockHttpServletRequestBuilder change(String path, String body) {
        return put(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions authenticated(MockHttpServletRequestBuilder request, String accountType, String sessionId)
            throws Exception {
        request.header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", OPERATOR)
                .header("X-Account-Type", accountType);
        if (sessionId != null) {
            request.header("X-Session-Id", sessionId);
        }
        return mvc.perform(request);
    }
}
