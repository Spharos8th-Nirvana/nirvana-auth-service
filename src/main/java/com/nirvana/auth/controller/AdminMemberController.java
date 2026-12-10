package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.admin.AdminMemberListRequest;
import com.nirvana.auth.dto.admin.AdminMemberListResponse;
import com.nirvana.auth.service.AdminMemberQueryService;
import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.RequireAccountType;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RequireAccountType(AccountType.ADMIN)
@RestController
@RequiredArgsConstructor
public class AdminMemberController {

    private final AdminMemberQueryService members;

    @Operation(summary = "일반 회원 목록 조회",
            description = "이메일 부분 검색과 가입 방식·계정 상태 필터를 지원합니다. 페이지는 0부터 시작합니다.")
    @GetMapping("/api/v1/admin/members")
    public ApiResponse<AdminMemberListResponse> listMembers(@Valid @ModelAttribute AdminMemberListRequest request) {
        return ApiResponse.ok(members.listMembers(request));
    }

    @Operation(summary = "일반 회원 상세 조회", description = "회원 UUID로 일반 회원의 계정 및 이름을 조회합니다.")
    @GetMapping("/api/v1/admin/members/{userUuid}")
    public ApiResponse<AdminMemberListResponse.Item> getMember(@PathVariable UUID userUuid) {
        return ApiResponse.ok(members.getMember(userUuid));
    }
}
