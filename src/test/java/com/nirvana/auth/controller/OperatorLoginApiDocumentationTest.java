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

class OperatorLoginApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String LOGIN = "/api/v1/auth/operators/login";
    private static final String ACCOUNT_UUID = "0f3c2b7e-5a41-4d0c-9a9e-3b7f1c2d4e5a";
    private static final String BODY = """
            {"email":"operator@example.invalid","password":"ExampleOperator1234!"}
            """;

    @Test
    void documentsSuccessfulOperatorLogin() throws Exception {
        var tokens = new TokenPair("example.access.token",
                "5d6acd75-b9bd-4dbc-850a-247fc5c0b549.exampleRefreshTokenValueExampleRefreshTok", 900);
        when(operatorLogin.login(any()))
                .thenReturn(new LoginResult(tokens, ACCOUNT_UUID, AccountType.OPERATOR, "ACTIVE"));

        submit(LOGIN, BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("example.access.token"))
                .andExpect(jsonPath("$.data.refreshToken").value(tokens.refreshToken()))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.accountUuid").value(ACCOUNT_UUID))
                .andExpect(jsonPath("$.data.accountType").value("OPERATOR"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andDo(document("auth/operator-login/succeeded"));

        var command = ArgumentCaptor.forClass(LoginCommand.class);
        verify(operatorLogin).login(command.capture());
        assertThat(command.getValue().email()).isEqualTo("operator@example.invalid");
        assertThat(command.getValue().password()).isEqualTo("ExampleOperator1234!");
    }

    @Test
    void documentsInvalidOperatorLoginRequest() throws Exception {
        expectError(submit(LOGIN, "{\"email\":\"not-an-email\"}"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[?(@.field == 'email')].reason").value("올바른 이메일 형식이 아닙니다."))
                .andExpect(jsonPath("$.error.details[?(@.field == 'password')].reason").value("필수 입력 항목입니다."))
                .andDo(document("auth/operator-login/validation-failed"));
    }

    @ParameterizedTest
    @CsvSource({
        "401, INVALID_CREDENTIALS, invalid-credentials",
        "403, ACCOUNT_SUSPENDED, account-suspended",
        "403, ACCOUNT_PENDING_APPROVAL, account-pending-approval",
        "429, LOGIN_LOCKED, login-locked",
        "503, SERVICE_UNAVAILABLE, service-unavailable"
    })
    void documentsOperatorLoginFailures(int statusCode, ErrorCode code, String scenario) throws Exception {
        when(operatorLogin.login(any())).thenThrow(new BusinessException(code));

        expectError(submit(LOGIN, BODY), statusCode, code.code())
                .andExpect(jsonPath("$.error.message").value(code.message()))
                .andDo(document("auth/operator-login/" + scenario));
    }

    @Test
    void exposesOperatorLoginInterfaceDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + LOGIN + "'].post.responses['200'].content['application/json']").exists())
                .andExpect(jsonPath("$.paths['" + LOGIN + "'].post.responses['403']").exists())
                .andExpect(jsonPath("$.paths['" + LOGIN + "'].post.responses['429']").exists());
    }
}
