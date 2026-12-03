package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.password.ResetPasswordRequest;
import com.nirvana.auth.dto.password.SendPasswordResetEmailRequest;
import com.nirvana.auth.dto.password.VerifyPasswordResetEmailRequest;
import com.nirvana.auth.dto.password.VerifyPasswordResetEmailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface PasswordResetApi {
    @Operation(summary = "비밀번호 재설정 인증번호 발송",
            description = "가입 이메일로 비밀번호 재설정 인증번호(5분 유효)를 보냅니다. 계정이 있는지 알리지 않도록 "
                    + "계정이 없거나 소셜 전용·탈퇴 완료여도 같은 204로 응답하고 메일은 보내지 않습니다. "
                    + "1분 재발송 제한도 계정 유무와 관계없이 똑같이 적용합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "요청 접수",
                content = @Content()),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED 또는 INVALID_REQUEST",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "EMAIL_RESEND_TOO_SOON",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "EMAIL_DELIVERY_FAILED 또는 SERVICE_UNAVAILABLE",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void send(SendPasswordResetEmailRequest request);

    @Operation(summary = "비밀번호 재설정 인증번호 확인",
            description = "인증번호가 맞으면 재설정 증빙 resetToken(30분·1회용)을 발급합니다. 5회 틀리면 그 인증번호는 무효입니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "resetToken 발급",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED, INVALID_REQUEST 또는 INVALID_EMAIL_VERIFICATION_CODE",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<VerifyPasswordResetEmailResponse> verify(VerifyPasswordResetEmailRequest request);

    @Operation(summary = "비밀번호 재설정",
            description = "resetToken을 확인하고 새 비밀번호로 바꿉니다. 새 비밀번호는 가입과 같은 정책(8~64자, "
                    + "대·소문자·숫자·!@#$%^&* 중 3종류 이상, UTF-8 72바이트 이하)을 따릅니다. "
                    + "성공하면 그 계정의 모든 세션을 끊고 로그인 실패 잠금을 지웁니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "재설정 성공",
                content = @Content()),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (정책 위반·확인값 불일치), INVALID_REQUEST "
                + "또는 INVALID_EMAIL_VERIFICATION_TOKEN (resetToken 만료·사용됨·이메일 불일치)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (세션을 끊지 못해 비밀번호도 바꾸지 않음)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void reset(ResetPasswordRequest request);
}
