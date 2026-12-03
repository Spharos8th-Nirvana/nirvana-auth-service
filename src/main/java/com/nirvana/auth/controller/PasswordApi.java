package com.nirvana.auth.controller;

import com.nirvana.auth.common.web.AuthenticatedUser;
import com.nirvana.auth.dto.account.ChangePasswordRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface PasswordApi {
    @Operation(summary = "비밀번호 변경",
            description = "현재 비밀번호를 확인한 뒤 새 비밀번호로 바꿉니다. 새 비밀번호는 가입과 같은 정책(8~64자, "
                    + "대·소문자·숫자·!@#$%^&* 중 3종류 이상, UTF-8 72바이트 이하)을 따릅니다. "
                    + "요청한 브라우저의 로그인은 유지하고 같은 계정의 다른 브라우저 세션은 모두 끊습니다. "
                    + "현재 세션은 Gateway가 Access Token의 sid로 붙이는 X-Session-Id로 알아냅니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "변경 성공"),
        @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (정책 위반·확인값 불일치·빈 값), "
                + "PASSWORD_MISMATCH (현재 비밀번호 불일치), INVALID_REQUEST (JSON 오류)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHORIZED (계정 없음·탈퇴 완료·신원 헤더 없음·X-Session-Id가 없거나 "
                + "이 계정의 살아 있는 세션이 아님) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "FORBIDDEN (일반 회원이 아님·소셜 전용 계정)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 장애로 세션을 끊지 못함. 비밀번호도 바뀌지 않음)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void changePassword(@Parameter(hidden = true) AuthenticatedUser user, ChangePasswordRequest request);
}
