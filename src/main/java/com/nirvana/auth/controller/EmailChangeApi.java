package com.nirvana.auth.controller;

import com.nirvana.auth.controller.EmailChangeController.EmailResponse;
import com.nirvana.auth.controller.EmailChangeController.VerificationResponse;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.ChangeEmailRequest;
import com.nirvana.auth.dto.account.SendEmailChangeCodeRequest;
import com.nirvana.auth.dto.account.VerifyEmailChangeCodeRequest;
import com.nirvana.internalauth.CurrentAccount;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface EmailChangeApi {

    @Operation(summary = "변경 이메일 인증번호 발송",
            description = "새 로그인 이메일로 6자리 인증번호를 보냅니다. 현재 이메일을 포함해 이미 사용 중인 주소에는 발송하지 않습니다. "
                    + "같은 주소에 대한 재발송은 1분 뒤부터 가능합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "인증번호 발송 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED 또는 INVALID_REQUEST"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_USED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "EMAIL_RESEND_TOO_SOON"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "EMAIL_DELIVERY_FAILED 또는 SERVICE_UNAVAILABLE")
    })
    void send(@Parameter(hidden = true) CurrentAccount user, SendEmailChangeCodeRequest request);

    @Operation(summary = "변경 이메일 인증번호 확인",
            description = "발송 요청에 사용한 이메일과 인증번호를 보내면 해당 회원과 이메일에 묶인 verificationToken을 받습니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "인증 성공", useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                description = "INVALID_EMAIL_VERIFICATION_CODE, VALIDATION_FAILED 또는 INVALID_REQUEST"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE")
    })
    ApiResponse<VerificationResponse> verify(@Parameter(hidden = true) CurrentAccount user,
                                              VerifyEmailChangeCodeRequest request);

    @Operation(summary = "로그인 이메일 변경",
            description = "인증한 이메일과 verificationToken으로 로그인 이메일을 변경합니다. 변경 후 요청한 세션을 제외한 나머지 세션을 종료합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "변경 성공", useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                description = "INVALID_EMAIL_VERIFICATION_TOKEN, VALIDATION_FAILED 또는 INVALID_REQUEST"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_USED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE")
    })
    ApiResponse<EmailResponse> change(@Parameter(hidden = true) CurrentAccount user, ChangeEmailRequest request);
}
