package com.nirvana.auth.controller;

import com.nirvana.auth.dto.account.ChangePasswordRequest;
import com.nirvana.auth.dto.operator.ChangeOperatorNameRequest;
import com.nirvana.auth.dto.operator.MyOperatorAccountResponse;
import com.nirvana.internalauth.CurrentAccount;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface OperatorMyAccountApi {
    @Operation(summary = "운영자 내 계정 조회",
            description = "로그인한 사찰 운영자(OWNER·직원) 본인의 계정 정보를 조회합니다(AUTH-103). "
                    + "Auth가 가진 계정 정보(operatorUuid, email, name, status)만 돌려줍니다. name은 OWNER면 담당자 이름, 직원이면 직원 이름입니다. 역할과 소속 사찰은 Member에서 조회합니다. "
                    + "일반 회원은 GET /api/v1/auth/me를 씁니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "조회 성공", useReturnTypeSchema = true),
        @ApiResponse(responseCode = "401", description = "UNAUTHORIZED (계정 없음·신원 헤더 없음) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "FORBIDDEN (운영자가 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    com.nirvana.auth.dto.ApiResponse<MyOperatorAccountResponse> me(@Parameter(hidden = true) CurrentAccount operator);

    @Operation(summary = "운영자 이름 변경",
            description = "로그인한 사찰 운영자(OWNER·직원)가 자기 이름을 바꿉니다(AUTH-106). "
                    + "이름은 AUTH-96 공통 규칙(공백만 불가, 최대 100자, 숫자·이모지 불가)을 따르며 앞뒤 공백을 뺀 값을 저장합니다. "
                    + "다른 운영자의 이름은 바꿀 수 없습니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "변경 성공. 저장한 이름을 돌려줍니다.", useReturnTypeSchema = true),
        @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (빈 값·100자 초과·숫자나 이모지 포함), INVALID_REQUEST (JSON 오류)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHORIZED (계정 없음·신원 헤더 없음) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "FORBIDDEN (운영자가 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    com.nirvana.auth.dto.ApiResponse<OperatorMyAccountController.NameResponse> changeName(
            @Parameter(hidden = true) CurrentAccount operator, ChangeOperatorNameRequest request);

    @Operation(summary = "운영자 비밀번호 변경",
            description = "로그인한 사찰 운영자가 현재 비밀번호를 확인한 뒤 새 비밀번호로 바꿉니다(AUTH-104). "
                    + "새 비밀번호는 가입과 같은 정책(AUTH-15)을 따릅니다. "
                    + "요청한 브라우저의 로그인은 유지하고 같은 계정의 다른 브라우저 세션은 모두 끊습니다. "
                    + "현재 세션은 Gateway가 Access Token의 sid로 붙이는 X-Session-Id로 알아냅니다. "
                    + "OWNER가 직원 비밀번호를 정하는 기능은 PUT /api/v1/auth/operators/staff/{operatorUuid}/password(AUTH-70)입니다.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "변경 성공"),
        @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (정책 위반·확인값 불일치·빈 값), "
                + "PASSWORD_MISMATCH (현재 비밀번호 불일치), INVALID_REQUEST (JSON 오류)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "401", description = "UNAUTHORIZED (계정 없음·신원 헤더 없음·X-Session-Id가 없거나 "
                + "이 계정의 살아 있는 세션이 아님) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "FORBIDDEN (운영자가 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 장애로 세션을 끊지 못함. 비밀번호도 바뀌지 않음)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void changePassword(@Parameter(hidden = true) CurrentAccount operator, ChangePasswordRequest request);
}
