package com.nirvana.auth.controller;

import com.nirvana.internalauth.PublicAccess;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.signup.SignupCommand;
import com.nirvana.auth.dto.signup.SignupRequest;
import com.nirvana.auth.dto.signup.SignupResponse;
import com.nirvana.auth.dto.signup.SignupResult;
import com.nirvana.auth.service.SignupService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@PublicAccess
@RestController
@RequiredArgsConstructor
public class EmailSignupController implements EmailSignupApi {

    private final SignupService signupService;

    @Override
    @PostMapping(path = "/api/v1/auth/signup", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SignupResponse> signup(@Valid @RequestBody SignupRequest request) {
        UserAccount.Gender gender = request.gender() == null ? null : UserAccount.Gender.valueOf(request.gender().name());
        var command = new SignupCommand(request.email(), request.password(), request.phone(), gender,
                request.name(), request.countryCode(), request.emailMarketingAgree(), request.smsMarketingAgree(),
                request.verificationToken());
        SignupResult result = signupService.signup(command);
        return ApiResponse.ok(SignupResponse.from(result));
    }
}
