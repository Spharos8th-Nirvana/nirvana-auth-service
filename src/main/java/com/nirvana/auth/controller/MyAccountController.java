package com.nirvana.auth.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.auth.common.web.AuthenticatedUser;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.MyAccountResponse;
import com.nirvana.auth.service.UserAccountService;

import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class MyAccountController implements MyAccountApi {

    private final UserAccountService userAccountService;

    @Override
    @GetMapping(path = "/api/v1/auth/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<MyAccountResponse> me(@Parameter(hidden = true) AuthenticatedUser user) {
        return ApiResponse.ok(MyAccountResponse.from(userAccountService.getMyAccount(user.userUuid())));
    }
}
