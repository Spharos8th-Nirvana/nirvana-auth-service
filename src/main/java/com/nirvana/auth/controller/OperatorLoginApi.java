package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.login.LoginRequest;
import com.nirvana.auth.dto.login.LoginResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface OperatorLoginApi {
    @Operation(summary = "사찰 운영자 로그인",
            description = "운영자 로그인 이메일과 비밀번호로 로그인하고 accessToken·refreshToken을 발급합니다. "
                    + "accountType은 OPERATOR이고, 역할·소속 사찰은 토큰에 넣지 않습니다(Member에서 확인). "
                    + "같은 이메일로 5회 실패하면 5분간 로그인할 수 없으며, 일반 회원·관리자 로그인과 따로 셉니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "로그인 성공",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED 또는 INVALID_REQUEST",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS (이메일이 없거나 비밀번호 불일치, 구분하지 않음)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ACCOUNT_SUSPENDED (INACTIVE·SUSPENDED 계정) 또는 ACCOUNT_PENDING_APPROVAL (가입 수동 심사 중)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429", description = "LOGIN_LOCKED (5회 실패 후 5분간)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 장애)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<LoginResponse> login(LoginRequest request);
}
