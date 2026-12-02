package com.nirvana.auth.controller;

import com.nirvana.auth.common.web.AuthenticatedUser;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.ChangeMarketingConsentRequest;
import com.nirvana.auth.dto.account.MarketingConsentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

interface MarketingConsentApi {
    @Operation(summary = "마케팅 수신 동의 조회",
            description = "로그인한 일반 회원의 이메일·SMS 마케팅 수신 동의와 마지막 동의 시각(UTC)을 조회합니다. "
                    + "동의한 적이 없는 항목의 시각은 null입니다. SMS 동의는 저장만 하고 현재 SMS 발송은 없습니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED (계정 없음·탈퇴 완료·신원 헤더 없음) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN (일반 회원이 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<MarketingConsentResponse> get(@Parameter(hidden = true) AuthenticatedUser user);

    @Operation(summary = "마케팅 수신 동의 변경",
            description = "emailAllowed, smsAllowed 중 보낸 항목만 바꿉니다. 둘 다 없으면 400입니다. "
                    + "거부에서 동의로 바뀐 항목만 동의 시각을 갱신하고, 동의를 철회해도 마지막 동의 시각은 남깁니다. "
                    + "값이 실제로 바뀌면 Notification 사본을 갱신하는 MarketingConsentChanged 이벤트를 발행합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "변경 후 동의 상태",
                useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "VALIDATION_FAILED (변경할 항목 없음) 또는 INVALID_REQUEST (JSON·타입 오류)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "UNAUTHORIZED (계정 없음·탈퇴 완료·신원 헤더 없음) 또는 INVALID_INTERNAL_TOKEN",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "FORBIDDEN (일반 회원이 아님)",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class)))
    })
    ApiResponse<MarketingConsentResponse> change(@Parameter(hidden = true) AuthenticatedUser user,
                                                 ChangeMarketingConsentRequest request);
}
