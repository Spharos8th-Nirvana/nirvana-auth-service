package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.staff.CreateStaffAccountRequest;
import com.nirvana.auth.dto.staff.CreateStaffAccountResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;

@Tag(name = "Internal - Staff Account", description = "Member가 내부망에서 직접 호출하는 직원 운영자 계정 API. Gateway 라우팅 대상에서 제외되며 사용자 Access Token은 사용하지 않습니다.")
interface StaffAccountApi {
    @Operation(summary = "직원 계정 생성",
            description = "접근 권한 · Member 내부 호출. OWNER의 직원 추가 요청으로 ACTIVE 운영자 계정을 만들고 직원 이름을 저장합니다(AUTH-65~67). "
                    + "같은 Idempotency-Key로 다시 보내면 처음 만든 계정을 돌려줍니다. 키는 24시간 보관합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "생성 성공(재시도 포함)",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                description = "VALIDATION_FAILED (이메일 형식, 비밀번호 정책, 이름 형식, 멱등 키 길이), INVALID_REQUEST (JSON 오류, 멱등 키 헤더 없음)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                description = "EMAIL_ALREADY_USED (다른 운영자 계정의 이메일), IDEMPOTENCY_CONFLICT (같은 키에 다른 이메일)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 장애)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<CreateStaffAccountResponse> create(
            @Parameter(description = "직원 추가 요청마다 Member가 정한 키(100자 이하). 재시도할 때 같은 값") String idempotencyKey,
            CreateStaffAccountRequest request);

    @Operation(summary = "직원 계정 삭제",
            description = "접근 권한 · Member 내부 호출. 소속 해제된 직원 계정을 Hard Delete하고 모든 세션을 끊습니다(AUTH-68·69). "
                    + "끊긴 세션은 기존 Access Token과 Refresh Token을 쓸 수 없습니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204", description = "삭제 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
                description = "OPERATOR_NOT_FOUND (이미 삭제됨. Member는 삭제 완료로 처리)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503",
                description = "SERVICE_UNAVAILABLE (Redis 장애로 세션을 끊지 못함. 계정도 지우지 않음)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    void delete(UUID operatorUuid);
}
