package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.account.AccountDetails;
import com.nirvana.auth.dto.account.UpdateMyAccountCommand;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;

class MyAccountUpdateApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String ME = "/api/v1/auth/me";
    private static final String USER = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";

    @Test
    void documentsUpdate() throws Exception {
        when(accounts.updateMyAccount(USER, new UpdateMyAccountCommand("01098765432", UserAccount.Gender.MALE)))
                .thenReturn(account("01098765432", UserAccount.Gender.MALE));

        authenticated(update("{\"phone\":\"01098765432\",\"gender\":\"MALE\"}"), "USER").andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userUuid").value(USER))
                .andExpect(jsonPath("$.data.phone").value("01098765432"))
                .andExpect(jsonPath("$.data.gender").value("MALE"))
                .andExpect(jsonPath("$.data.email").value("member@example.com"))
                .andDo(document("auth/me/update-succeeded"));
    }

    @Test
    void clearsGenderWhenOmittedOrNull() throws Exception {
        var command = new UpdateMyAccountCommand("01098765432", null);
        when(accounts.updateMyAccount(USER, command)).thenReturn(account("01098765432", null));

        authenticated(update("{\"phone\":\"01098765432\"}"), "USER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(Matchers.hasKey("gender")))
                .andExpect(jsonPath("$.data.gender").value(Matchers.nullValue()));
        authenticated(update("{\"phone\":\"01098765432\",\"gender\":null}"), "USER").andExpect(status().isOk());
        verify(accounts, org.mockito.Mockito.times(2)).updateMyAccount(USER, command);
    }

    @Test
    void documentsInvalidPhone() throws Exception {
        expectError(authenticated(update("{\"phone\":\"010-9876-5432\",\"gender\":\"MALE\"}"), "USER"),
                400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("phone"))
                .andDo(document("auth/me/update-validation-failed"));
        verify(accounts, never()).updateMyAccount(anyString(), any());
    }

    @Test
    void rejectsMissingPhone() throws Exception {
        expectError(authenticated(update("{\"gender\":\"MALE\"}"), "USER"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("phone"));
        verify(accounts, never()).updateMyAccount(anyString(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"+821098765432", "821098765432", "02012345678", "01212345678",
            "010123456", "010123456789", "010 9876 5432", "12345"})
    void rejectsNonDomesticMobileNumber(String phone) throws Exception {
        expectError(authenticated(update("{\"phone\":\"" + phone + "\"}"), "USER"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("phone"));
        verify(accounts, never()).updateMyAccount(anyString(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0101234567", "01012345678", "0111234567", "01612345678", "01712345678",
            "01812345678", "01912345678"})
    void acceptsDomesticMobileNumber(String phone) throws Exception {
        var command = new UpdateMyAccountCommand(phone, null);
        when(accounts.updateMyAccount(USER, command)).thenReturn(account(phone, null));

        authenticated(update("{\"phone\":\"" + phone + "\"}"), "USER").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone").value(phone));
    }

    @Test
    void rejectsUnsupportedGender() throws Exception {
        expectError(authenticated(update("{\"phone\":\"01098765432\",\"gender\":\"OTHER\"}"), "USER"),
                400, "INVALID_REQUEST");
        verify(accounts, never()).updateMyAccount(anyString(), any());
    }

    @Test
    void rejectsRequestWithoutGateway() throws Exception {
        expectError(mvc.perform(update("{\"phone\":\"01098765432\"}")), 401, "INVALID_INTERNAL_TOKEN");
        verify(accounts, never()).updateMyAccount(anyString(), any());
    }

    @Test
    void rejectsNonUserAccount() throws Exception {
        expectError(authenticated(update("{\"phone\":\"01098765432\"}"), "OPERATOR"), 403, "FORBIDDEN");
        verify(accounts, never()).updateMyAccount(anyString(), any());
    }

    @Test
    void rejectsMissingOrWithdrawnAccount() throws Exception {
        when(accounts.updateMyAccount(eq(USER), any())).thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        expectError(authenticated(update("{\"phone\":\"01098765432\"}"), "USER"), 401, "UNAUTHORIZED");
    }

    private static AccountDetails account(String phone, UserAccount.Gender gender) {
        return new AccountDetails(USER, "member@example.com", phone, gender,
                UserAccount.SignupType.GENERAL, UserAccount.Status.ACTIVE, Instant.parse("2026-11-30T01:02:03Z"));
    }

    private static MockHttpServletRequestBuilder update(String body) {
        return put(ME).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions authenticated(MockHttpServletRequestBuilder request, String accountType) throws Exception {
        return mvc.perform(request.header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", USER)
                .header("X-Account-Type", accountType));
    }
}
