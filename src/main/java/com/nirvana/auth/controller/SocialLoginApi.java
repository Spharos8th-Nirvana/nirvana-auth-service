package com.nirvana.auth.controller;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.signup.SignupResponse;
import com.nirvana.auth.dto.social.SocialCallbackRequest;
import com.nirvana.auth.dto.social.SocialSignupRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;

public interface SocialLoginApi {

    @Operation(summary = "소셜 로그인 시작", description = "브라우저 검증값의 SHA-256을 받아 제공자 인증으로 이동합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "302", description = "제공자 인증 URL"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "잘못된 제공자 또는 검증값"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "인증 서비스 사용 불가")
    })
    ResponseEntity<Void> authorize(SocialProvider provider, @Pattern(regexp = "[a-f0-9]{64}") String browserChallenge);

    @Operation(summary = "소셜 OAuth 콜백",
            description = "기존 연결 계정에는 로그인 토큰을, 신규 가입에는 socialSignupToken과 이메일을 반환합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "로그인 성공 또는 가입 증빙"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "요청 검증 또는 소셜 인증 실패"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ACCOUNT_SUSPENDED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "인증 서비스 사용 불가")
    })
    ResponseEntity<ApiResponse<Object>> callback(SocialProvider provider, @Valid @RequestBody SocialCallbackRequest request);

    @Operation(summary = "소셜 회원가입",
            description = "네이버 제공 이메일 또는 카카오·구글이 인증한 이메일 그대로 가입하면 verificationToken을 생략할 수 있습니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "가입 계정 생성"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "입력 또는 가입 증빙 검증 실패"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_USED")
    })
    ResponseEntity<ApiResponse<SignupResponse>> signup(@Valid @RequestBody SocialSignupRequest request);
}
