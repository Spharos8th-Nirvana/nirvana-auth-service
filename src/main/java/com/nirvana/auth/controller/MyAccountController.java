package com.nirvana.auth.controller;

import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.LoginAccount;
import com.nirvana.internalauth.RequireAccountType;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.MyAccountResponse;
import com.nirvana.auth.dto.account.UpdateMyAccountCommand;
import com.nirvana.auth.dto.account.UpdateMyAccountRequest;
import com.nirvana.auth.service.UserAccountService;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RequireAccountType(AccountType.USER)
@RestController
@RequiredArgsConstructor
public class MyAccountController implements MyAccountApi {

    private final UserAccountService userAccountService;

    @Override
    @GetMapping(path = "/api/v1/auth/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<MyAccountResponse> me(@Parameter(hidden = true) @LoginAccount CurrentAccount user) {
        return ApiResponse.ok(MyAccountResponse.from(userAccountService.getMyAccount(user.accountId().toString())));
    }

    @Override
    @PutMapping(path = "/api/v1/auth/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<MyAccountResponse> update(@Parameter(hidden = true) @LoginAccount CurrentAccount user,
                                                 @Valid @RequestBody UpdateMyAccountRequest request) {
        UserAccount.Gender gender = request.gender() == null ? null : UserAccount.Gender.valueOf(request.gender().name());
        var command = new UpdateMyAccountCommand(request.phone(), gender);
        return ApiResponse.ok(MyAccountResponse.from(userAccountService.updateMyAccount(user.accountId().toString(), command)));
    }
}
