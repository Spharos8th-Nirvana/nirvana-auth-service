package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.signup.SignupResult;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SignupApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String SEND = "/api/v1/auth/signup/email-verification/send";
    private static final String VERIFY = "/api/v1/auth/signup/email-verification/verify";
    private static final String SIGNUP = "/api/v1/auth/signup";
    private static final String EMAIL = "member@example.invalid";
    private static final UUID TOKEN = UUID.fromString("5d6acd75-b9bd-4dbc-850a-247fc5c0b549");
    private static final String ACCOUNT_UUID = "74497355-d7cb-494f-8220-e9eb186c1e8c";
    private static final String SEND_BODY = """
            {"email":"member@example.invalid","accountType":"USER"}
            """;
    private static final String VERIFY_BODY = """
            {"email":"member@example.invalid","code":"123456","accountType":"USER"}
            """;
    private static final String SIGNUP_BODY = """
            {
              "email": "member@example.invalid",
              "password": "ExampleSignup1234!",
              "passwordConfirmation": "ExampleSignup1234!",
              "name": "테스트회원",
              "phone": "01000000000",
              "requiredTermsAgreed": true,
              "verificationToken": "5d6acd75-b9bd-4dbc-850a-247fc5c0b549"
            }
            """;

    @Test
    void documentsSuccessfulSendWithoutResponseBody() throws Exception {
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);

        submit(SEND, SEND_BODY).andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andDo(document("auth/send/accepted"));
    }

    @Test
    void documentsInvalidSendRequest() throws Exception {
        expectError(submit(SEND, "{\"accountType\":\"USER\"}"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("email"))
                .andExpect(jsonPath("$.error.details[0].reason").value("필수 입력 항목입니다."))
                .andDo(document("auth/send/validation-failed"));
    }

    @Test
    void documentsMalformedJson() throws Exception {
        expectError(submit(SEND, "{"), 400, "INVALID_REQUEST")
                .andDo(document("auth/send/invalid-request"));
    }

    @Test
    void documentsSendToUsedEmail() throws Exception {
        expectError(submit(SEND, SEND_BODY), 409, "EMAIL_ALREADY_USED")
                .andDo(document("auth/send/email-already-used"));
    }

    @ParameterizedTest
    @CsvSource({
        "429, EMAIL_RESEND_TOO_SOON, resend-too-soon",
        "503, EMAIL_DELIVERY_FAILED, delivery-failed"
    })
    void documentsEmailSendFailures(int statusCode, ErrorCode code, String scenario) throws Exception {
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);
        doThrow(new BusinessException(code)).when(verification).sendCode(EMAIL);

        expectError(submit(SEND, SEND_BODY), statusCode, code.code()).andDo(document("auth/send/" + scenario));
    }

    @Test
    void requiresAccountTypeForSend() throws Exception {
        expectError(submit(SEND, "{\"email\":\"member@example.invalid\"}"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("accountType"))
                .andExpect(jsonPath("$.error.details[0].reason").value("가입 유형을 입력해주세요."))
                .andDo(document("auth/send/account-type-required"));
        verifyNoInteractions(accounts, verification, ownerSignup);
    }

    @Test
    void documentsOperatorSendCheckedAgainstOperatorAccounts() throws Exception {
        submit(SEND, SEND_BODY.replace("USER", "OPERATOR")).andExpect(status().isNoContent())
                .andDo(document("auth/send/operator-accepted"));

        verify(ownerSignup).sendEmailCode(EMAIL);
        verifyNoInteractions(accounts, verification);
    }

    @Test
    void documentsOperatorVerificationIssuesOperatorToken() throws Exception {
        when(operatorVerification.verifyCode(EMAIL, "123456")).thenReturn(TOKEN);

        submit(VERIFY, VERIFY_BODY.replace("USER", "OPERATOR")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationToken").value(TOKEN.toString()))
                .andDo(document("auth/verify/operator-verified"));
        verifyNoInteractions(verification);
    }

    @Test
    void documentsSuccessfulVerification() throws Exception {
        when(verification.verifyCode(EMAIL, "123456")).thenReturn(TOKEN);

        submit(VERIFY, VERIFY_BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationToken").value(TOKEN.toString()))
                .andDo(document("auth/verify/verified"));
    }

    @Test
    void documentsInvalidVerificationCode() throws Exception {
        when(verification.verifyCode(EMAIL, "123456")).thenThrow(new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_CODE));

        expectError(submit(VERIFY, VERIFY_BODY), 400, "INVALID_EMAIL_VERIFICATION_CODE")
                .andDo(document("auth/verify/invalid-code"));
    }

    @Test
    void documentsVerificationStorageUnavailable() throws Exception {
        when(verification.verifyCode(EMAIL, "123456")).thenThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE));

        expectError(submit(VERIFY, VERIFY_BODY), 503, "SERVICE_UNAVAILABLE")
                .andDo(document("auth/verify/service-unavailable"));
    }

    @Test
    void documentsSuccessfulSignup() throws Exception {
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);
        doReturn(new SignupResult(ACCOUNT_UUID, UserAccount.Status.PENDING_REGISTRATION)).when(signup).signup(any());

        submit(SIGNUP, SIGNUP_BODY).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.userUuid").value(ACCOUNT_UUID))
                .andExpect(jsonPath("$.data.status").value("PENDING_REGISTRATION"))
                .andDo(document("auth/signup/created"));
    }

    @Test
    void documentsInvalidSignupToken() throws Exception {
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);
        doThrow(new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN)).when(signup).signup(any());

        expectError(submit(SIGNUP, SIGNUP_BODY), 400, "INVALID_EMAIL_VERIFICATION_TOKEN")
                .andDo(document("auth/signup/invalid-token"));
    }

    @Test
    void documentsMissingTermsAgreement() throws Exception {
        expectError(submit(SIGNUP, SIGNUP_BODY.replace(": true", ": false")), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("requiredTermsAgreed"))
                .andDo(document("auth/signup/validation-failed"));
    }

    @Test
    void documentsSignupWithUsedEmail() throws Exception {
        expectError(submit(SIGNUP, SIGNUP_BODY), 409, "EMAIL_ALREADY_USED")
                .andDo(document("auth/signup/email-already-used"));
    }

    @Test
    void documentsUnexpectedSignupError() throws Exception {
        when(accounts.isEmailAvailable(EMAIL)).thenThrow(new IllegalStateException("Example unexpected failure"));

        expectError(submit(SIGNUP, SIGNUP_BODY), 500, "INTERNAL_SERVER_ERROR")
                .andDo(document("auth/signup/internal-error"));
    }

    @Test
    void exposesInterfaceDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + SEND + "'].post.responses['204'].content").doesNotExist())
                .andExpect(jsonPath("$.paths['" + SEND + "'].post.responses['429']").exists())
                .andExpect(jsonPath("$.paths['" + VERIFY + "'].post.responses['200'].content['application/json']").exists())
                .andExpect(jsonPath("$.paths['" + SIGNUP + "'].post.responses['201'].content['application/json']").exists())
                .andExpect(jsonPath("$.paths['" + SIGNUP + "'].post.responses['409']").exists());
    }

}
