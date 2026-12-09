package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.service.WithdrawalService;
import com.nirvana.internalauth.CurrentAccount;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "회원 탈퇴", description = "로그인한 일반 회원의 탈퇴 신청과 취소")
interface WithdrawalApi {

    @Operation(summary = "회원 탈퇴 신청",
            description = "로그인한 일반 회원의 계정이 ACTIVE이면 탈퇴를 신청합니다. 요청 본문은 필요 없습니다. "
                    + "응답의 WITHDRAWN_PENDING, withdrawalRequestedAt, gracePeriodEndsAt으로 탈퇴 대기 상태와 유예 기간을 표시할 수 있습니다. "
                    + "신청 후 7일이 지나면 활성화된 서버 작업이 예약·결제 상태를 확인해 탈퇴를 완료합니다. "
                    + "완료 조건을 충족하지 않으면 탈퇴 대기 상태가 이어집니다. 완료 시 계정은 WITHDRAWN으로 전환되고 "
                    + "개인정보는 익명화되며 세션은 폐기됩니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "202", description = "신청 접수 및 7일 유예 기간 시작"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "INVALID_ACCOUNT_STATUS (ACTIVE가 아닌 계정)"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 접근 실패)")
    })
    ApiResponse<WithdrawalService.Requested> request(@Parameter(hidden = true) CurrentAccount user);

    @Operation(summary = "회원 탈퇴 신청 취소",
            description = "탈퇴 대기 중인 일반 회원이 gracePeriodEndsAt 전에 신청을 취소하면 계정이 ACTIVE로 돌아갑니다. "
                    + "요청 본문은 필요 없습니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "취소 완료 및 ACTIVE 전환"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409",
                description = "INVALID_ACCOUNT_STATUS (취소할 신청이 없거나 유예 기간이 끝남)"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE (Redis 접근 실패)")
    })
    ApiResponse<WithdrawalController.Cancelled> cancel(@Parameter(hidden = true) CurrentAccount user);
}
