package com.nirvana.auth.controller;

import com.nirvana.auth.common.web.AuthenticatedUser;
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

@RestController
@RequestMapping("/api/v1/auth/me")
@RequiredArgsConstructor
public class EmailChangeController {
    private final EmailChangeService emailChange;

    @PostMapping("/email-verification/send")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(@Parameter(hidden = true) AuthenticatedUser user,
                     @Valid @RequestBody SendEmailChangeCodeRequest request) {
        emailChange.sendCode(user.userUuid(), request.email());
    }

    @PostMapping("/email-verification/verify")
    public ApiResponse<VerificationResponse> verify(@Parameter(hidden = true) AuthenticatedUser user,
                                                    @Valid @RequestBody VerifyEmailChangeCodeRequest request) {
        return ApiResponse.ok(new VerificationResponse(
                emailChange.verifyCode(user.userUuid(), request.email(), request.code())));
    }

    @PatchMapping("/email")
    public ApiResponse<EmailResponse> change(@Parameter(hidden = true) AuthenticatedUser user,
                                            @Valid @RequestBody ChangeEmailRequest request) {
        return ApiResponse.ok(new EmailResponse(emailChange.change(
                user.userUuid(), user.sessionId(), request.email(), request.verificationToken())));
    }

    public record VerificationResponse(UUID verificationToken) {
    }

    public record EmailResponse(String email) {
    }
}
