package com.nirvana.auth.controller;

import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.auth.dto.staff.ResetStaffPasswordRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.UUID;

interface StaffPasswordApi {
    @Operation(summary = "직원 비밀번호 초기화",
            description = "추가 권한 · 본인 사찰의 OWNER. 사찰 OWNER가 본인 사찰 직원의 새 비밀번호를 정합니다(AUTH-70). Member의 최신 소속으로 "
                    + "호출자가 OWNER인지, 대상이 같은 사찰의 OWNER 아닌 직원인지 확인합니다. 새 비밀번호는 가입과 같은 "
                    + "정책(8~64자, 대·소문자·숫자·!@#$%^&* 중 3종류 이상, UTF-8 72바이트 이하)을 따릅니다. "
                    + "바꾼 뒤 그 직원의 로그인 세션을 모두 끊습니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "초기화 성공"),
        @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (정책 위반·빈 값), INVALID_REQUEST (JSON 오류·UUID 형식)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHORIZED (신원 헤더 없음) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "FORBIDDEN (운영자가 아님, 사찰 OWNER가 아님, 다른 사찰 직원, 본인·OWNER 대상)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "404", description = "OPERATOR_NOT_FOUND (직원 계정이 이미 삭제됨)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Member 또는 Redis 장애. 비밀번호는 바뀌지 않음)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void resetPassword(@Parameter(hidden = true) CurrentAccount operator,
                       @Parameter(description = "비밀번호를 바꿀 직원의 운영자 UUID") UUID operatorUuid,
                       ResetStaffPasswordRequest request);
}
