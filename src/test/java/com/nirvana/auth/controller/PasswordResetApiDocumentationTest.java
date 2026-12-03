package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.nirvana.auth.dto.password.ResetPasswordCommand;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;

class PasswordResetApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String SEND = "/api/v1/auth/password-reset/email-verification/send";
    private static final String VERIFY = "/api/v1/auth/password-reset/email-verification/verify";
    private static final String RESET = "/api/v1/auth/password/reset";
    private static final String EMAIL = "member@example.com";
    private static final UUID TOKEN = UUID.fromString("0b7e2f4a-3c1d-4e5f-8a9b-1c2d3e4f5a6b");
    private static final String RESET_BODY = "{\"email\":\"member@example.com\",\"resetToken\":\"" + TOKEN
            + "\",\"newPassword\":\"NewPassw0rd!\",\"newPasswordConfirmation\":\"NewPassw0rd!\"}";

    @Test
    void documentsSend() throws Exception {
        submit(SEND, "{\"email\":\"member@example.com\"}").andExpect(status().isNoContent())
                .andDo(document("auth/password-reset/send/accepted"));
        verify(passwordReset).sendCode(EMAIL);
    }

    @Test
    void documentsResendTooSoon() throws Exception {
        doThrow(new BusinessException(ErrorCode.EMAIL_RESEND_TOO_SOON)).when(passwordReset).sendCode(EMAIL);

        expectError(submit(SEND, "{\"email\":\"member@example.com\"}"), 429, "EMAIL_RESEND_TOO_SOON")
                .andDo(document("auth/password-reset/send/resend-too-soon"));
    }

    @Test
    void rejectsInvalidEmailOnSend() throws Exception {
        expectError(submit(SEND, "{\"email\":\"invalid\"}"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("email"));
        verify(passwordReset, never()).sendCode(anyString());
    }

    @Test
    void documentsVerify() throws Exception {
        when(passwordReset.verifyCode(EMAIL, "123456")).thenReturn(TOKEN);

        submit(VERIFY, "{\"email\":\"member@example.com\",\"code\":\"123456\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.resetToken").value(TOKEN.toString()))
                .andDo(document("auth/password-reset/verify/verified"));
    }

    @Test
    void documentsInvalidCode() throws Exception {
        when(passwordReset.verifyCode(EMAIL, "123456"))
                .thenThrow(new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_CODE));

        expectError(submit(VERIFY, "{\"email\":\"member@example.com\",\"code\":\"123456\"}"),
                400, "INVALID_EMAIL_VERIFICATION_CODE")
                .andDo(document("auth/password-reset/verify/invalid-code"));
    }

    @Test
    void rejectsMalformedCode() throws Exception {
        expectError(submit(VERIFY, "{\"email\":\"member@example.com\",\"code\":\"12ab\"}"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("code"));
        verify(passwordReset, never()).verifyCode(anyString(), anyString());
    }

    @Test
    void documentsReset() throws Exception {
        submit(RESET, RESET_BODY).andExpect(status().isNoContent())
                .andDo(document("auth/password-reset/reset/no-content"));
        verify(passwordReset).reset(new ResetPasswordCommand(EMAIL, TOKEN, "NewPassw0rd!"));
    }

    @Test
    void documentsPasswordPolicyViolation() throws Exception {
        String body = "{\"email\":\"member@example.com\",\"resetToken\":\"" + TOKEN
                + "\",\"newPassword\":\"short\",\"newPasswordConfirmation\":\"short\"}";

        expectError(submit(RESET, body), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[*].field").value(
                        org.hamcrest.Matchers.hasItem("newPasswordLengthValid")))
                .andDo(document("auth/password-reset/reset/validation-failed"));
        verify(passwordReset, never()).reset(any());
    }

    @Test
    void rejectsMismatchedConfirmationAndMissingToken() throws Exception {
        String mismatched = "{\"email\":\"member@example.com\",\"resetToken\":\"" + TOKEN
                + "\",\"newPassword\":\"NewPassw0rd!\",\"newPasswordConfirmation\":\"OtherPassw0rd!\"}";
        expectError(submit(RESET, mismatched), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("newPasswordConfirmed"));

        String missingToken = "{\"email\":\"member@example.com\","
                + "\"newPassword\":\"NewPassw0rd!\",\"newPasswordConfirmation\":\"NewPassw0rd!\"}";
        expectError(submit(RESET, missingToken), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("resetToken"));
        verify(passwordReset, never()).reset(any());
    }

    @Test
    void documentsInvalidResetToken() throws Exception {
        doThrow(new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN)).when(passwordReset).reset(any());

        expectError(submit(RESET, RESET_BODY), 400, "INVALID_EMAIL_VERIFICATION_TOKEN")
                .andDo(document("auth/password-reset/reset/invalid-token"));
    }

    @Test
    void documentsSessionRevocationFailure() throws Exception {
        doThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE)).when(passwordReset).reset(any());

        expectError(submit(RESET, RESET_BODY), 503, "SERVICE_UNAVAILABLE")
                .andDo(document("auth/password-reset/reset/service-unavailable"));
    }
}
