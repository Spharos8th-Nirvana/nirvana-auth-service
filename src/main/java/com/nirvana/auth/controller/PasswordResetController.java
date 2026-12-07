package com.nirvana.auth.controller;

import com.nirvana.internalauth.PublicAccess;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.password.ResetPasswordCommand;
import com.nirvana.auth.dto.password.ResetPasswordRequest;
import com.nirvana.auth.dto.password.SendPasswordResetEmailRequest;
import com.nirvana.auth.dto.password.VerifyPasswordResetEmailRequest;
import com.nirvana.auth.dto.password.VerifyPasswordResetEmailResponse;
import com.nirvana.auth.service.PasswordResetService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@PublicAccess
@RestController
@RequiredArgsConstructor
public class PasswordResetController implements PasswordResetApi {

    private final PasswordResetService passwordReset;

    @Override
    @PostMapping("/api/v1/auth/password-reset/email-verification/send")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(@Valid @RequestBody SendPasswordResetEmailRequest request) {
        passwordReset.sendCode(request.email());
    }

    @Override
    @PostMapping(path = "/api/v1/auth/password-reset/email-verification/verify", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<VerifyPasswordResetEmailResponse> verify(@Valid @RequestBody VerifyPasswordResetEmailRequest request) {
        return ApiResponse.ok(new VerifyPasswordResetEmailResponse(passwordReset.verifyCode(request.email(), request.code())));
    }

    @Override
    @PostMapping("/api/v1/auth/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@Valid @RequestBody ResetPasswordRequest request) {
        passwordReset.reset(new ResetPasswordCommand(request.email(), request.resetToken(), request.newPassword()));
    }
}
