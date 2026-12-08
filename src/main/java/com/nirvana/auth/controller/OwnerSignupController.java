package com.nirvana.auth.controller;

import com.nirvana.internalauth.PublicAccess;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.signup.OwnerSignupRequest;
import com.nirvana.auth.service.OwnerSignupService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@PublicAccess
@RestController
@RequiredArgsConstructor
public class OwnerSignupController implements OwnerSignupApi {
    private final OwnerSignupService signup;

    @Override
    @PostMapping(path = "/api/v1/auth/operators/signup", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<OwnerSignupService.Result> signup(@Valid @RequestBody OwnerSignupRequest request) {
        var command = new OwnerSignupService.Command(request.email(), request.password(), request.name(),
                request.verificationToken(), request.registrationType().name(),
                request.registrationNumber(), request.businessName(), request.representativeName(),
                request.openingDate(), request.certificateMediaUuid());
        return ApiResponse.ok(signup.signup(command));
    }
}
