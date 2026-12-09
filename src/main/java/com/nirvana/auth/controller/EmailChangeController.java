package com.nirvana.auth.controller;

import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.LoginAccount;
import com.nirvana.internalauth.RequireAccountType;

import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.ChangeEmailRequest;
import com.nirvana.auth.dto.account.SendEmailChangeCodeRequest;
import com.nirvana.auth.dto.account.VerifyEmailChangeCodeRequest;
import com.nirvana.auth.service.EmailChangeService;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RequireAccountType(AccountType.USER)
@RestController
@RequestMapping("/api/v1/auth/me")
@RequiredArgsConstructor
public class EmailChangeController implements EmailChangeApi {
    private final EmailChangeService emailChange;

    @Override
    @PostMapping("/email-verification/send")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(@Parameter(hidden = true) @LoginAccount CurrentAccount user,
                     @Valid @RequestBody SendEmailChangeCodeRequest request) {
        emailChange.sendCode(user.accountId().toString(), request.email());
    }

    @Override
    @PostMapping("/email-verification/verify")
    public ApiResponse<VerificationResponse> verify(@Parameter(hidden = true) @LoginAccount CurrentAccount user,
                                                    @Valid @RequestBody VerifyEmailChangeCodeRequest request) {
        return ApiResponse.ok(new VerificationResponse(
                emailChange.verifyCode(user.accountId().toString(), request.email(), request.code())));
    }

    @Override
    @PatchMapping("/email")
    public ApiResponse<EmailResponse> change(@Parameter(hidden = true) @LoginAccount CurrentAccount user,
                                            @Valid @RequestBody ChangeEmailRequest request) {
        return ApiResponse.ok(new EmailResponse(emailChange.change(
                user.accountId().toString(), java.util.Objects.toString(user.sessionId(), null), request.email(), request.verificationToken())));
    }

    public record VerificationResponse(UUID verificationToken) {
    }

    public record EmailResponse(String email) {
    }
}
