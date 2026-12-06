package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class StaffPasswordApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String OWNER = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";
    private static final String STAFF = "8e1f2d3c-4b5a-4c6d-9e8f-0a1b2c3d4e5f";
    private static final String PATH = "/api/v1/auth/operators/staff/" + STAFF + "/password";
    private static final String TEMPLATE = "/api/v1/auth/operators/staff/{operatorUuid}/password";
    private static final String VALID = """
            {"newPassword":"NewPass1!"}""";

    @Test
    void documentsReset() throws Exception {
        authenticated(reset(VALID), "OPERATOR").andExpect(status().isNoContent())
                .andDo(document("auth/operators/staff/password/no-content"));

        verify(staffAccounts).resetPassword(OWNER, STAFF, "NewPass1!");
    }

    @Test
    void documentsForbidden() throws Exception {
        doThrow(new BusinessException(ErrorCode.FORBIDDEN)).when(staffAccounts).resetPassword(OWNER, STAFF, "NewPass1!");

        expectError(authenticated(reset(VALID), "OPERATOR"), 403, "FORBIDDEN")
                .andDo(document("auth/operators/staff/password/forbidden"));
    }

    @Test
    void documentsDeletedStaff() throws Exception {
        doThrow(new BusinessException(ErrorCode.OPERATOR_NOT_FOUND))
                .when(staffAccounts).resetPassword(OWNER, STAFF, "NewPass1!");

        expectError(authenticated(reset(VALID), "OPERATOR"), 404, "OPERATOR_NOT_FOUND")
                .andDo(document("auth/operators/staff/password/operator-not-found"));
    }

    @Test
    void documentsPolicyViolation() throws Exception {
        expectError(authenticated(reset("""
                {"newPassword":"short"}"""), "OPERATOR"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[*].field", Matchers.hasItem("newPassword")))
                .andDo(document("auth/operators/staff/password/validation-failed"));
        verifyNotCalled();
    }

    @Test
    void forbidsNonOperatorAccounts() throws Exception {
        expectError(authenticated(reset(VALID), "USER"), 403, "FORBIDDEN");
        verifyNotCalled();
    }

    @Test
    void rejectsRequestWithoutGateway() throws Exception {
        expectError(mvc.perform(reset(VALID)), 401, "INVALID_INTERNAL_TOKEN");
        verifyNotCalled();
    }

    @Test
    void hidesAuthenticatedOperatorFromInterfaceDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + TEMPLATE + "'].put.parameters[*].name",
                        Matchers.contains("operatorUuid")))
                .andExpect(jsonPath("$.paths['" + TEMPLATE + "'].put.requestBody").exists());
    }

    private void verifyNotCalled() {
        verify(staffAccounts, never()).resetPassword(any(), any(), any());
    }

    private static MockHttpServletRequestBuilder reset(String body) {
        return put(PATH).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions authenticated(MockHttpServletRequestBuilder request, String accountType) throws Exception {
        return mvc.perform(request.header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", OWNER)
                .header("X-Account-Type", accountType));
    }
}
