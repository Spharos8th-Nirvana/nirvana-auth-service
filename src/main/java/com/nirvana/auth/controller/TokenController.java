package com.nirvana.auth.controller;

import com.nirvana.internalauth.PublicAccess;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.token.LogoutRequest;
import com.nirvana.auth.dto.token.TokenRefreshRequest;
import com.nirvana.auth.dto.token.TokenRefreshResponse;
import com.nirvana.auth.service.SessionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@PublicAccess
@RestController
@RequiredArgsConstructor
public class TokenController implements TokenApi {

    private final SessionService sessionService;

    @Override
    @PostMapping(path = "/api/v1/auth/token/refresh", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<TokenRefreshResponse> refresh(@Valid @RequestBody TokenRefreshRequest request) {
        return ApiResponse.ok(TokenRefreshResponse.from(sessionService.refresh(request.refreshToken())));
    }

    @Override
    @PostMapping("/api/v1/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) LogoutRequest request) {
        if (request != null && request.refreshToken() != null) {
            sessionService.logout(request.refreshToken());
        }
    }
}
