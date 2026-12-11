package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.signup.OwnerSignupRequest;
import com.nirvana.auth.service.OwnerSignupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface OwnerSignupApi {
    @Operation(summary = "사찰 OWNER 가입 심사 신청", description = "가입 이메일 인증(accountType=OPERATOR)으로 받은 토큰과 필수 약관 동의를 확인한 뒤 운영자 계정을 증빙 등록 대기 상태로 접수합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "202", description = "가입 신청 접수",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED, INVALID_REQUEST 또는 INVALID_EMAIL_VERIFICATION_TOKEN"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_USED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE")
    })
    ApiResponse<OwnerSignupService.Result> signup(OwnerSignupRequest request);
}
