package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.token.LogoutRequest;
import com.nirvana.auth.dto.token.TokenRefreshRequest;
import com.nirvana.auth.dto.token.TokenRefreshResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface TokenApi {
    @Operation(summary = "토큰 재발급",
            description = "refreshToken으로 새 accessToken과 새 refreshToken을 발급합니다. 기존 refreshToken은 더 쓸 수 없습니다. "
                    + "이미 쓴 refreshToken이 다시 오면 그 로그인 세션을 끊습니다. 최초 로그인부터 30일까지만 재발급할 수 있습니다. "
                    + "401이면 프론트는 저장한 토큰을 지우고 로그인 화면으로 이동합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "재발급 성공",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED 또는 INVALID_REQUEST",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED (무효·재사용·30일 초과)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 장애)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<TokenRefreshResponse> refresh(TokenRefreshRequest request);

    @Operation(summary = "로그아웃",
            description = "refreshToken이 속한 로그인 세션만 끊고, 남은 accessToken도 쓸 수 없게 합니다. "
                    + "refreshToken이 없거나 이미 끊긴 세션이어도 204입니다. 프론트는 응답과 상관없이 저장한 토큰을 지웁니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "로그아웃 처리"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 장애로 세션을 끊지 못함)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void logout(LogoutRequest request);
}
