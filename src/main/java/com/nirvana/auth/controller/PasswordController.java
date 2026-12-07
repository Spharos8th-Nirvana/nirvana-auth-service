package com.nirvana.auth.controller;

import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.LoginAccount;
import com.nirvana.internalauth.RequireAccountType;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.auth.dto.account.ChangePasswordRequest;
import com.nirvana.auth.service.PasswordChangeService;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RequireAccountType(AccountType.USER)
@RestController
@RequiredArgsConstructor
public class PasswordController implements PasswordApi {

    private final PasswordChangeService passwordChangeService;

    @Override
    @PutMapping("/api/v1/auth/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Parameter(hidden = true) @LoginAccount CurrentAccount user,
                               @Valid @RequestBody ChangePasswordRequest request) {
        passwordChangeService.change(user.accountId().toString(), java.util.Objects.toString(user.sessionId(), null), request.currentPassword(),
                request.newPassword());
    }
}
