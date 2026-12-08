package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.ChangePasswordRequest;
import com.nirvana.auth.dto.operator.ChangeOperatorNameRequest;
import com.nirvana.auth.dto.operator.MyOperatorAccountResponse;
import com.nirvana.auth.service.OperatorAccountService;
import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.internalauth.LoginAccount;
import com.nirvana.internalauth.RequireAccountType;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RequireAccountType(AccountType.OPERATOR)
@RestController
@RequiredArgsConstructor
public class OperatorMyAccountController implements OperatorMyAccountApi {

    private final OperatorAccountService operatorAccounts;

    @Override
    @GetMapping(path = "/api/v1/auth/operators/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<MyOperatorAccountResponse> me(@Parameter(hidden = true) @LoginAccount CurrentAccount operator) {
        return ApiResponse.ok(operatorAccounts.getMyAccount(operator.accountId().toString()));
    }

    @Override
    @PatchMapping(path = "/api/v1/auth/operators/me/name", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<NameResponse> changeName(@Parameter(hidden = true) @LoginAccount CurrentAccount operator,
                                                @Valid @RequestBody ChangeOperatorNameRequest request) {
        return ApiResponse.ok(new NameResponse(
                operatorAccounts.changeName(operator.accountId().toString(), request.name())));
    }

    @Override
    @PutMapping("/api/v1/auth/operators/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Parameter(hidden = true) @LoginAccount CurrentAccount operator,
                               @Valid @RequestBody ChangePasswordRequest request) {
        operatorAccounts.changePassword(operator.accountId().toString(), Objects.toString(operator.sessionId(), null),
                request.currentPassword(), request.newPassword());
    }

    public record NameResponse(String name) {
    }
}
