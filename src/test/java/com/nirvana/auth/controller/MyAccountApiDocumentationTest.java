package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.account.AccountDetails;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;

class MyAccountApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String ME = "/api/v1/auth/me";
    private static final String USER = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";

    @Test
    void documentsMyAccount() throws Exception {
        when(accounts.getMyAccount(USER)).thenReturn(account(UserAccount.Gender.FEMALE));

        request(TestInternalTokens.SECRET, USER, "USER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userUuid").value(USER))
                .andExpect(jsonPath("$.data.email").value("member@example.com"))
                .andExpect(jsonPath("$.data.phone").value("01012345678"))
                .andExpect(jsonPath("$.data.gender").value("FEMALE"))
                .andExpect(jsonPath("$.data.signupType").value("GENERAL"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.requiredTermsAgreedAt").value("2026-11-30T01:02:03Z"))
                .andDo(document("auth/me/succeeded"));
    }

    @Test
    void returnsNullGenderWhenNotSelected() throws Exception {
        when(accounts.getMyAccount(USER)).thenReturn(account(null));

        request(TestInternalTokens.SECRET, USER, "USER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.hasKey("gender")))
                .andExpect(jsonPath("$.data.gender").value(org.hamcrest.Matchers.nullValue()));
    }

    private static AccountDetails account(UserAccount.Gender gender) {
        return new AccountDetails(USER, "member@example.com", "01012345678", gender,
                UserAccount.SignupType.GENERAL, UserAccount.Status.ACTIVE, Instant.parse("2026-11-30T01:02:03Z"));
    }

    @Test
    void documentsRequestWithoutGateway() throws Exception {
        expectError(mvc.perform(get(ME)), 401, "UNAUTHORIZED")
                .andDo(document("auth/me/invalid-internal-token"));
        verify(accounts, never()).getMyAccount(anyString());
    }

    @Test
    void rejectsWrongSecret() throws Exception {
        expectError(request("wrong-" + TestInternalTokens.SECRET, USER, "USER"), 401, "INVALID_INTERNAL_TOKEN");
        verify(accounts, never()).getMyAccount(anyString());
    }

    @Test
    void rejectsMissingOrMalformedIdentityHeaders() throws Exception {
        expectError(mvc.perform(get(ME).header("X-Internal-Token", TestInternalTokens.SECRET)), 401, "UNAUTHORIZED");
        expectError(request(TestInternalTokens.SECRET, "not-a-uuid", "USER"), 401, "INVALID_INTERNAL_TOKEN");
        expectError(mvc.perform(get(ME).header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", USER)), 401, "INVALID_INTERNAL_TOKEN");
        verify(accounts, never()).getMyAccount(anyString());
    }

    @Test
    void documentsNonUserAccount() throws Exception {
        expectError(request(TestInternalTokens.SECRET, USER, "OPERATOR"), 403, "FORBIDDEN")
                .andDo(document("auth/me/forbidden"));
    }

    @Test
    void documentsMissingAccount() throws Exception {
        when(accounts.getMyAccount(USER)).thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        expectError(request(TestInternalTokens.SECRET, USER, "USER"), 401, "UNAUTHORIZED")
                .andDo(document("auth/me/unauthorized"));
    }

    @Test
    void hidesAuthenticatedUserFromInterfaceDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + ME + "'].get.responses['200'].content['application/json']").exists())
                .andExpect(jsonPath("$.paths['" + ME + "'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['" + ME + "'].get.requestBody").doesNotExist());
    }

    private ResultActions request(String token, String userId, String accountType) throws Exception {
        MockHttpServletRequestBuilder request = get(ME)
                .header("X-Internal-Token", token)
                .header("X-User-Id", userId)
                .header("X-Account-Type", accountType);
        return mvc.perform(request);
    }
}
