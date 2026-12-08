package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.ChangeEmailRequest;
import com.nirvana.auth.dto.account.SendEmailChangeCodeRequest;
import com.nirvana.auth.dto.account.VerifyEmailChangeCodeRequest;
import com.nirvana.auth.service.OperatorEmailChangeService;
import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.internalauth.LoginAccount;
import com.nirvana.internalauth.RequireAccountType;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 사찰 운영자 본인의 로그인 이메일 변경 (AUTH-105). */
@RequireAccountType(AccountType.OPERATOR)
@RestController
@RequestMapping("/api/v1/auth/operators/me")
@RequiredArgsConstructor
public class OperatorEmailChangeController implements OperatorEmailChangeApi {
    private final OperatorEmailChangeService emailChange;

    @Override
    @PostMapping("/email-verification/send")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(@Parameter(hidden = true) @LoginAccount CurrentAccount operator,
                     @Valid @RequestBody SendEmailChangeCodeRequest request) {
        emailChange.sendCode(operator.accountId().toString(), request.email());
    }

    @Override
    @PostMapping("/email-verification/verify")
    public ApiResponse<VerificationResponse> verify(@Parameter(hidden = true) @LoginAccount CurrentAccount operator,
                                                    @Valid @RequestBody VerifyEmailChangeCodeRequest request) {
        return ApiResponse.ok(new VerificationResponse(
                emailChange.verifyCode(operator.accountId().toString(), request.email(), request.code())));
    }

    @Override
    @PatchMapping("/email")
    public ApiResponse<EmailResponse> change(@Parameter(hidden = true) @LoginAccount CurrentAccount operator,
                                             @Valid @RequestBody ChangeEmailRequest request) {
        return ApiResponse.ok(new EmailResponse(emailChange.change(operator.accountId().toString(),
                Objects.toString(operator.sessionId(), null), request.email(), request.verificationToken())));
    }

    public record VerificationResponse(UUID verificationToken) {
    }

    public record EmailResponse(String email) {
    }
}
