package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.admin.AdminAccountListRequest;
import com.nirvana.auth.dto.admin.AdminAccountListResponse;
import com.nirvana.auth.service.AdminAccountQueryService;
import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.RequireAccountType;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

@RequireAccountType(AccountType.ADMIN)
@RestController
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminAccountQueryService accounts;

    @Operation(summary = "관리자 계정 목록 조회",
            description = "삭제되지 않은 계정을 최근 생성 순으로 조회합니다. 페이지 번호는 0부터 시작합니다.")
    @GetMapping("/api/v1/admin/admin-accounts")
    public ApiResponse<AdminAccountListResponse> listAccounts(
            @Valid @ModelAttribute AdminAccountListRequest request) {
        return ApiResponse.ok(accounts.listAccounts(request.page(), request.size()));
    }
}
