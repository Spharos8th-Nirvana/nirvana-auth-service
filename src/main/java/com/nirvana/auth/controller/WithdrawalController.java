package com.nirvana.auth.controller;

import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.LoginAccount;
import com.nirvana.internalauth.RequireAccountType;

import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.service.WithdrawalService;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RequireAccountType(AccountType.USER)
@RestController
@RequestMapping("/api/v1/auth/me/withdrawal")
@RequiredArgsConstructor
public class WithdrawalController implements WithdrawalApi {
    private final WithdrawalService withdrawals;

    @Override
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<WithdrawalService.Requested> request(@Parameter(hidden = true) @LoginAccount CurrentAccount user) {
        return ApiResponse.ok(withdrawals.request(user.accountId().toString()));
    }

    @Override
    @DeleteMapping
    public ApiResponse<Cancelled> cancel(@Parameter(hidden = true) @LoginAccount CurrentAccount user) {
        return ApiResponse.ok(new Cancelled(withdrawals.cancel(user.accountId().toString())));
    }

    public record Cancelled(Status status) {
    }
}
