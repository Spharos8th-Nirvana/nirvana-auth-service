package com.nirvana.auth.controller;

import static org.hamcrest.Matchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.nirvana.auth.exception.GlobalExceptionHandler;
import com.nirvana.auth.service.OperatorSignupEmailVerificationService;
import com.nirvana.auth.service.OwnerSignupService;
import com.nirvana.auth.service.SignupEmailVerificationService;
import com.nirvana.auth.service.SignupService;
import com.nirvana.auth.service.UserAccountService;

class SignupEmailVerificationControllerTest {

    private static final String PATH = "/api/v1/auth/signup/email-verification/send";
    private static final String EMAIL = "tester@example.invalid";
    private static final String REQUEST = "{\"email\":\"tester@example.invalid\",\"accountType\":\"USER\"}";

    private final UserAccountService accounts = mock(UserAccountService.class);
    private final SignupEmailVerificationService verification = mock(SignupEmailVerificationService.class);
    private final SignupService signup = new SignupService(verification, accounts);
    private final OperatorSignupEmailVerificationService operatorVerification =
            mock(OperatorSignupEmailVerificationService.class);
    private final OwnerSignupService ownerSignup = mock(OwnerSignupService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new SignupEmailVerificationController(verification, signup, operatorVerification, ownerSignup),
            new EmailSignupController(signup))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void sendsCodeWhenEmailIsAvailable() throws Exception {
        when(accounts.isEmailAvailable(EMAIL)).thenReturn(true);

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isNoContent());

        verify(verification).sendCode(EMAIL);
    }

    @Test
    void sendsOperatorCodeWithoutCheckingUserAccounts() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"tester@example.invalid\",\"accountType\":\"OPERATOR\"}"))
                .andExpect(status().isNoContent());

        verify(ownerSignup).sendEmailCode(EMAIL);
        verifyNoInteractions(accounts, verification);
    }

    @Test
    void verifiesOperatorCodeWithOperatorVerification() throws Exception {
        var token = java.util.UUID.randomUUID();
        when(operatorVerification.verifyCode(EMAIL, "123456")).thenReturn(token);

        mvc.perform(post("/api/v1/auth/signup/email-verification/verify").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"tester@example.invalid\",\"code\":\"123456\",\"accountType\":\"OPERATOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationToken").value(token.toString()));

        verifyNoInteractions(verification);
    }

    @Test
    void rejectsUnknownAccountType() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"tester@example.invalid\",\"accountType\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));

        verifyNoInteractions(accounts, verification, ownerSignup);
    }

    @Test
    void rejectsDuplicateEmailWithoutSendingCode() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_USED"))
                .andExpect(jsonPath("$.error.details").doesNotExist());

        verifyNoInteractions(verification);
    }

    @Test
    void rejectsInvalidEmailBeforeCheckingAvailability() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"invalid\",\"accountType\":\"USER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details[0].field").value("email"))
                .andExpect(jsonPath("$.error.details[0].reason").value("올바른 이메일 형식이 아닙니다."));

        verifyNoInteractions(accounts, verification);
    }

    @Test
    void returnsCommonErrorForMalformedJson() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"));
        verifyNoInteractions(accounts, verification);
    }

    @Test
    void preservesFrameworkAndAccessStatuses() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
        mvc.perform(get("/missing")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));

        when(accounts.isEmailAvailable(EMAIL))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void hidesUnexpectedCauseFromClient() throws Exception {
        when(accounts.isEmailAvailable(EMAIL)).thenThrow(new IllegalStateException("Internal failure"));

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.error.message").value("서버 오류가 발생했습니다."))
                .andExpect(jsonPath("$.error.traceId").isNotEmpty());
    }

    @Test
    void identifiesUnacceptedTermsAndPasswordMismatchByInputField() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content("""
                {
                  "email": "tester@example.invalid",
                  "password": "TestSignup1234!",
                  "passwordConfirmation": "DifferentSignup1234!",
                  "name": "Tester",
                  "phone": "01012345678",
                  "requiredTermsAgreed": false,
                  "verificationToken": "5d6acd75-b9bd-4dbc-850a-247fc5c0b549"
                }
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details[?(@.field == 'requiredTermsAgreed')].reason")
                        .value(contains("필수 약관에 동의해야 가입할 수 있습니다.")))
                .andExpect(jsonPath("$.error.details[?(@.field == 'passwordConfirmation')].reason")
                        .value(contains("비밀번호와 비밀번호 확인이 일치하지 않습니다.")));

        verifyNoInteractions(accounts, verification);
    }
}
