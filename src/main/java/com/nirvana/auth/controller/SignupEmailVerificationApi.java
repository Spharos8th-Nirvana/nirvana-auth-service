package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.signup.email.SendSignupEmailRequest;
import com.nirvana.auth.dto.signup.email.VerifySignupEmailRequest;
import com.nirvana.auth.dto.signup.email.VerifySignupEmailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface SignupEmailVerificationApi {
    @Operation(summary = "가입 이메일 인증번호 발송",
            description = "accountType이 USER면 일반 회원, OPERATOR면 사찰 운영자 계정 기준으로 이메일 중복을 확인한 뒤 인증번호를 보냅니다. "
                    + "심사 대기 중인 운영자 이메일은 재신청을 위해 발송을 허용합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "인증번호 발송 완료",
                content = @Content()),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED 또는 INVALID_REQUEST",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_USED",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "EMAIL_RESEND_TOO_SOON",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "EMAIL_DELIVERY_FAILED 또는 SERVICE_UNAVAILABLE",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "INTERNAL_SERVER_ERROR",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void send(SendSignupEmailRequest request);

    @Operation(summary = "가입 이메일 인증번호 검증",
            description = "발송 때와 같은 accountType으로 확인합니다. 발급한 토큰은 같은 계정 유형의 가입 API에서만 쓸 수 있습니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "이메일 인증 증빙 발급",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED, INVALID_REQUEST 또는 INVALID_EMAIL_VERIFICATION_CODE",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "INTERNAL_SERVER_ERROR",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<VerifySignupEmailResponse> verify(VerifySignupEmailRequest request);
}
