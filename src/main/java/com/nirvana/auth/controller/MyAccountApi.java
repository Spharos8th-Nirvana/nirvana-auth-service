package com.nirvana.auth.controller;

import com.nirvana.auth.common.web.AuthenticatedUser;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.MyAccountResponse;
import com.nirvana.auth.dto.account.UpdateMyAccountRequest;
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

    @Operation(summary = "내 계정 정보 변경",
            description = "휴대전화 번호와 성별을 통째로 교체합니다. phone은 필수이며 국내 휴대전화 번호만 받습니다(01X로 시작하는 숫자 10~11자리, 하이픈·공백 없이)."
                    + "gender는 MALE·FEMALE이며, 보내지 않거나 null이면 미입력으로 저장합니다. "
                    + "인증·중복 검사는 하지 않습니다. 응답은 내 계정 조회와 같습니다. "
                    + "이름·닉네임·국가는 Member의 PUT /profiles/me, 이메일·비밀번호는 별도 API로 바꿉니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "변경 후 계정 정보",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (phone 누락·형식 오류) 또는 INVALID_REQUEST (JSON 오류·지원하지 않는 gender 값)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED (계정 없음·탈퇴 완료·신원 헤더 없음) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN (일반 회원이 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<MyAccountResponse> update(@Parameter(hidden = true) AuthenticatedUser user,
                                          UpdateMyAccountRequest request);
}
