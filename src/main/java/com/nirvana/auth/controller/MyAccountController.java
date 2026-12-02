package com.nirvana.auth.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.auth.common.web.AuthenticatedUser;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.MyAccountResponse;
import com.nirvana.auth.dto.account.UpdateMyAccountCommand;
import com.nirvana.auth.dto.account.UpdateMyAccountRequest;
import com.nirvana.auth.service.UserAccountService;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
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

    @Override
    @PutMapping(path = "/api/v1/auth/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<MyAccountResponse> update(@Parameter(hidden = true) AuthenticatedUser user,
                                                 @Valid @RequestBody UpdateMyAccountRequest request) {
        UserAccount.Gender gender = request.gender() == null ? null : UserAccount.Gender.valueOf(request.gender().name());
        var command = new UpdateMyAccountCommand(request.phone(), gender);
        return ApiResponse.ok(MyAccountResponse.from(userAccountService.updateMyAccount(user.userUuid(), command)));
    }
}
