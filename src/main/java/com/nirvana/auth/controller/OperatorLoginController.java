package com.nirvana.auth.controller;

import com.nirvana.internalauth.PublicAccess;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.login.LoginCommand;
import com.nirvana.auth.dto.login.LoginRequest;
import com.nirvana.auth.dto.login.LoginResponse;
import com.nirvana.auth.service.OperatorLoginService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@PublicAccess
@RestController
@RequiredArgsConstructor
public class OperatorLoginController implements OperatorLoginApi {

    private final OperatorLoginService operatorLoginService;

    @Override
    @PostMapping(path = "/api/v1/auth/operators/login", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        var result = operatorLoginService.login(new LoginCommand(request.email(), request.password()));
        return ApiResponse.ok(LoginResponse.from(result));
    }
}
