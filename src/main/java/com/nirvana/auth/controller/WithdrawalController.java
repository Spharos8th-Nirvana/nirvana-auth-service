package com.nirvana.auth.controller;

import com.nirvana.auth.common.web.AuthenticatedUser;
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

@RestController
@RequestMapping("/api/v1/auth/me/withdrawal")
@RequiredArgsConstructor
public class WithdrawalController {
    private final WithdrawalService withdrawals;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<WithdrawalService.Requested> request(@Parameter(hidden = true) AuthenticatedUser user) {
        return ApiResponse.ok(withdrawals.request(user.userUuid()));
    }

    @DeleteMapping
    public ApiResponse<Cancelled> cancel(@Parameter(hidden = true) AuthenticatedUser user) {
        return ApiResponse.ok(new Cancelled(withdrawals.cancel(user.userUuid())));
    }

    public record Cancelled(Status status) {
    }
}
