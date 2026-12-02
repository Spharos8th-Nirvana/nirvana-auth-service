package com.nirvana.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginResult;
import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class AdminLoginApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String LOGIN = "/api/v1/auth/admins/login";
    private static final String ACCOUNT_UUID = "8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b";
    private static final String BODY = """
            {"email":"admin@example.invalid","password":"ExampleAdmin1234!"}
            """;

    @Test
    void documentsSuccessfulAdminLogin() throws Exception {
        var tokens = new TokenPair("example.access.token",
                "5d6acd75-b9bd-4dbc-850a-247fc5c0b549.exampleRefreshTokenValueExampleRefreshTok", 900);
        when(adminLogin.login(any())).thenReturn(new LoginResult(tokens, ACCOUNT_UUID, AccountType.ADMIN, "ACTIVE"));

        submit(LOGIN, BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("example.access.token"))
                .andExpect(jsonPath("$.data.refreshToken").value(tokens.refreshToken()))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.accountUuid").value(ACCOUNT_UUID))
                .andExpect(jsonPath("$.data.accountType").value("ADMIN"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andDo(document("auth/admin-login/succeeded"));

        var command = ArgumentCaptor.forClass(LoginCommand.class);
        verify(adminLogin).login(command.capture());
        assertThat(command.getValue().email()).isEqualTo("admin@example.invalid");
        assertThat(command.getValue().password()).isEqualTo("ExampleAdmin1234!");
    }

    @Test
    void documentsInvalidAdminLoginRequest() throws Exception {
        expectError(submit(LOGIN, "{\"email\":\"not-an-email\"}"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[?(@.field == 'email')].reason").value("올바른 이메일 형식이 아닙니다."))
                .andExpect(jsonPath("$.error.details[?(@.field == 'password')].reason").value("필수 입력 항목입니다."))
                .andDo(document("auth/admin-login/validation-failed"));
    }

    @ParameterizedTest
    @CsvSource({
        "401, INVALID_CREDENTIALS, invalid-credentials",
        "403, ACCOUNT_SUSPENDED, account-suspended",
        "429, LOGIN_LOCKED, login-locked",
        "503, SERVICE_UNAVAILABLE, service-unavailable"
    })
    void documentsAdminLoginFailures(int statusCode, ErrorCode code, String scenario) throws Exception {
        when(adminLogin.login(any())).thenThrow(new BusinessException(code));

        expectError(submit(LOGIN, BODY), statusCode, code.code())
                .andExpect(jsonPath("$.error.message").value(code.message()))
                .andDo(document("auth/admin-login/" + scenario));
    }

    @Test
    void exposesAdminLoginInterfaceDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + LOGIN + "'].post.responses['200'].content['application/json']").exists())
                .andExpect(jsonPath("$.paths['" + LOGIN + "'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['" + LOGIN + "'].post.responses['429']").exists());
    }
}
