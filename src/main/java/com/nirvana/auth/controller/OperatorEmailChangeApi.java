package com.nirvana.auth.controller;

import com.nirvana.auth.controller.OperatorEmailChangeController.EmailResponse;
import com.nirvana.auth.controller.OperatorEmailChangeController.VerificationResponse;
import com.nirvana.auth.dto.account.ChangeEmailRequest;
import com.nirvana.auth.dto.account.SendEmailChangeCodeRequest;
import com.nirvana.auth.dto.account.VerifyEmailChangeCodeRequest;
import com.nirvana.internalauth.CurrentAccount;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface OperatorEmailChangeApi {
    @Operation(summary = "운영자 변경 이메일 인증번호 발송",
            description = "로그인한 사찰 운영자(OWNER·직원)가 바꿀 이메일로 6자리 인증번호를 받습니다(AUTH-105). "
                    + "다른 운영자 계정이 쓰는 이메일(본인 현재 이메일 포함)이면 보내지 않습니다. 재발송은 1분 뒤부터입니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "발송 성공"),
        @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (이메일 형식·빈 값), INVALID_REQUEST (JSON 오류)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHORIZED (신원 헤더 없음·계정 없음) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "FORBIDDEN (운영자가 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_USED (다른 운영자 계정이 사용 중)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "429", description = "EMAIL_RESEND_TOO_SOON (마지막 발송 후 1분 안 지남)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "503", description = "EMAIL_DELIVERY_FAILED (메일 발송 실패), SERVICE_UNAVAILABLE (Redis 장애)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void send(@Parameter(hidden = true) CurrentAccount operator, SendEmailChangeCodeRequest request);

    @Operation(summary = "운영자 변경 이메일 인증번호 확인",
            description = "인증번호가 맞으면 이 계정과 이 이메일에만 쓸 수 있는 verificationToken(30분)을 돌려줍니다(AUTH-105).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "인증 성공", useReturnTypeSchema = true),
        @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED, INVALID_EMAIL_VERIFICATION_CODE (번호 틀림·5분 지남·5회 실패)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHORIZED 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "FORBIDDEN (운영자가 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    com.nirvana.auth.dto.ApiResponse<VerificationResponse> verify(@Parameter(hidden = true) CurrentAccount operator,
                                                                  VerifyEmailChangeCodeRequest request);

    @Operation(summary = "운영자 이메일 변경",
            description = "인증한 새 이메일로 로그인 이메일을 바꿉니다(AUTH-105). 운영자 계정 안에서 중복을 다시 확인하고, "
                    + "요청한 브라우저 세션(X-Session-Id)만 남기고 나머지 세션을 끊습니다. 세션을 끊지 못하면 이메일도 그대로입니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "변경 성공", useReturnTypeSchema = true),
        @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED, INVALID_EMAIL_VERIFICATION_TOKEN (30분 지남·이미 사용·다른 이메일)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHORIZED 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "FORBIDDEN (운영자가 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_USED (그사이 다른 운영자가 사용)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 장애. 이메일은 바뀌지 않음)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    com.nirvana.auth.dto.ApiResponse<EmailResponse> change(@Parameter(hidden = true) CurrentAccount operator,
                                                           ChangeEmailRequest request);
}
