package com.nirvana.auth.controller;

import com.nirvana.auth.common.web.AuthenticatedUser;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.MyAccountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface MyAccountApi {
    @Operation(summary = "내 계정 조회",
            description = "로그인한 일반 회원의 계정 정보를 조회합니다. 프론트는 Authorization: Bearer {accessToken}만 보내고, "
                    + "Gateway가 검증한 뒤 X-User-Id·X-Account-Type과 공유 시크릿(X-Internal-Token)을 붙여 전달합니다. "
                    + "gender는 가입할 때 선택하지 않았으면 null입니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED (계정 없음·탈퇴 완료·신원 헤더 없음) 또는 INVALID_INTERNAL_TOKEN (Gateway를 거치지 않아 시크릿이 없거나 다름)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN (일반 회원이 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<MyAccountResponse> me(@Parameter(hidden = true) AuthenticatedUser user);
}
