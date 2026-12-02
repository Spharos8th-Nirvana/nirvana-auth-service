package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.nirvana.auth.dto.account.MarketingConsentResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;

class MarketingConsentApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String PATH = "/api/v1/auth/me/marketing-consents";
    private static final String USER = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";
    private static final Instant AGREED = Instant.parse("2026-11-30T01:02:03Z");

    @Test
    void documentsGet() throws Exception {
        when(marketingConsents.get(USER)).thenReturn(new MarketingConsentResponse(true, false, AGREED, null));

        authenticated(get(PATH)).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.emailAllowed").value(true))
                .andExpect(jsonPath("$.data.smsAllowed").value(false))
                .andExpect(jsonPath("$.data.emailConsentedAt").value("2026-11-30T01:02:03Z"))
                .andExpect(jsonPath("$.data").value(Matchers.hasKey("smsConsentedAt")))
                .andExpect(jsonPath("$.data.smsConsentedAt").value(Matchers.nullValue()))
                .andDo(document("auth/me/marketing-consents/get-succeeded"));
    }

    @Test
    void documentsChange() throws Exception {
        when(marketingConsents.change(USER, null, true))
                .thenReturn(new MarketingConsentResponse(true, true, AGREED, Instant.parse("2026-12-02T04:05:06Z")));

        authenticated(change("{\"smsAllowed\":true}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailAllowed").value(true))
                .andExpect(jsonPath("$.data.smsAllowed").value(true))
                .andExpect(jsonPath("$.data.smsConsentedAt").value("2026-12-02T04:05:06Z"))
                .andDo(document("auth/me/marketing-consents/change-succeeded"));
    }

    @Test
    void documentsChangeWithoutAnyItem() throws Exception {
        expectError(authenticated(change("{}")), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("anyConsentPresent"))
                .andDo(document("auth/me/marketing-consents/change-validation-failed"));
        verify(marketingConsents, never()).change(anyString(), any(), any());
    }

    @Test
    void rejectsNonBooleanValue() throws Exception {
        expectError(authenticated(change("{\"emailAllowed\":\"yes\"}")), 400, "INVALID_REQUEST");
        verify(marketingConsents, never()).change(anyString(), any(), any());
    }

    @Test
    void rejectsRequestWithoutGateway() throws Exception {
        expectError(mvc.perform(get(PATH)), 401, "INVALID_INTERNAL_TOKEN");
        expectError(mvc.perform(change("{\"emailAllowed\":true}")), 401, "INVALID_INTERNAL_TOKEN");
        verify(marketingConsents, never()).get(anyString());
        verify(marketingConsents, never()).change(anyString(), any(), any());
    }

    @Test
    void rejectsNonUserAccount() throws Exception {
        expectError(mvc.perform(get(PATH).header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", USER).header("X-Account-Type", "OPERATOR")), 403, "FORBIDDEN");
    }

    @Test
    void rejectsMissingAccount() throws Exception {
        when(marketingConsents.get(USER)).thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        expectError(authenticated(get(PATH)), 401, "UNAUTHORIZED");
    }

    @Test
    void hidesAuthenticatedUserFromInterfaceDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + PATH + "'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['" + PATH + "'].patch.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['" + PATH + "'].patch.requestBody").exists());
    }

    private static MockHttpServletRequestBuilder change(String body) {
        return patch(PATH).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions authenticated(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", USER)
                .header("X-Account-Type", "USER"));
    }
}
