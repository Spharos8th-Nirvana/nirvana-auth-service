package com.nirvana.auth.controller;

import com.nirvana.internalauth.PublicAccess;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.signup.email.SendSignupEmailRequest;
import com.nirvana.auth.dto.signup.email.VerifySignupEmailRequest;
import com.nirvana.auth.dto.signup.email.VerifySignupEmailResponse;
import com.nirvana.auth.service.OperatorSignupEmailVerificationService;
import com.nirvana.auth.service.OwnerSignupService;
import com.nirvana.auth.service.SignupEmailVerificationService;
import com.nirvana.auth.service.SignupService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 가입 이메일 인증. 일반 회원과 사찰 운영자가 같은 API를 쓰고 accountType으로 나눈다(AUTH-04·13·59). */
@PublicAccess
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth/signup/email-verification")

public class SignupEmailVerificationController implements SignupEmailVerificationApi {

    private final SignupEmailVerificationService verification;
    private final SignupService signup;
    private final OperatorSignupEmailVerificationService operatorVerification;
    private final OwnerSignupService ownerSignup;

    @Override
    @PostMapping("/send")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(@Valid @RequestBody SendSignupEmailRequest request) {
        switch (request.accountType()) {
            case USER -> signup.sendEmailCode(request.email());
            case OPERATOR -> ownerSignup.sendEmailCode(request.email());
        }
    }

    @Override
    @PostMapping(path = "/verify", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<VerifySignupEmailResponse> verify(@Valid @RequestBody VerifySignupEmailRequest request) {
        var token = switch (request.accountType()) {
            case USER -> verification.verifyCode(request.email(), request.code());
            case OPERATOR -> operatorVerification.verifyCode(request.email(), request.code());
        };
        return ApiResponse.ok(new VerifySignupEmailResponse(token));
    }
}
