package com.nirvana.auth.controller;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.signup.SignupResponse;
import com.nirvana.auth.dto.social.SocialCallbackRequest;
import com.nirvana.auth.dto.social.SocialSignupRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;

public interface SocialLoginApi {

    @Operation(summary = "소셜 로그인 시작",
            description = "KAKAO, NAVER, GOOGLE 중 하나의 인증 화면으로 브라우저를 이동시킵니다. "
                    + "Next에서 난수 32바이트를 소문자 16진수 64자로 인코딩한 browserVerifier를 보관하고, "
                    + "그 문자열의 SHA-256을 소문자 16진수로 인코딩해 browserChallenge로 보냅니다. "
                    + "Auth가 발급하는 state는 5분 동안 유효합니다. "
                    + "302 확인은 브라우저 주소창에서 열거나 리다이렉트를 따라가지 않는 curl로 테스트할 수 있습니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "302", description = "제공자 인증 화면으로 이동",
                headers = @Header(name = "Location", description = "제공자 인증 URL", schema = @Schema(type = "string", format = "uri"))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "잘못된 제공자 또는 검증값"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "인증 서비스 사용 불가")
    })
    ResponseEntity<Void> authorize(
            @Parameter(description = "OAuth 제공자", example = "KAKAO") SocialProvider provider,
            @Parameter(description = "browserVerifier 문자열의 SHA-256, 소문자 16진수 64자",
                    example = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
            @Pattern(regexp = "[a-f0-9]{64}") String browserChallenge);

    @Operation(summary = "소셜 OAuth 콜백",
            description = "프론트 콜백 페이지를 처리하는 Next 서버가 제공자의 code·state와 시작 시 보관한 browserVerifier를 보냅니다. "
                    + "state는 제공자와 검증값이 일치할 때 한 번 사용할 수 있습니다. 기존 회원의 data는 일반 로그인과 같습니다. "
                    + "신규 회원의 data에는 10분 동안 유효한 socialSignupToken과 제공자 이메일이 들어갑니다. 이메일은 null일 수 있습니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "로그인 성공 또는 가입 증빙",
                content = @Content(mediaType = "application/json", examples = {
                    @ExampleObject(name = "기존 회원", value = """
                            {"success":true,"data":{"accessToken":"example-access-token","refreshToken":"example-refresh-token","expiresIn":900,"accountUuid":"8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b","accountType":"USER","status":"ACTIVE"},"error":null}
                            """),
                    @ExampleObject(name = "신규 가입", value = """
                            {"success":true,"data":{"socialSignupToken":"8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b","email":"member@example.invalid"},"error":null}
                            """)
                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                description = "SOCIAL_AUTH_FAILED (state 만료·재사용, 검증값 불일치, 제공자 인증 실패), VALIDATION_FAILED 또는 INVALID_REQUEST"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "ACCOUNT_SUSPENDED"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "인증 서비스 사용 불가")
    })
    ResponseEntity<ApiResponse<Object>> callback(SocialProvider provider, @Valid @RequestBody SocialCallbackRequest request);

    @Operation(summary = "소셜 회원가입",
            description = "콜백에서 받은 socialSignupToken과 이름, 이메일, 국내 휴대전화 번호, 필수 약관 동의를 보냅니다. "
                    + "네이버 제공 이메일 또는 카카오·구글이 인증한 이메일 그대로 가입하면 verificationToken을 생략할 수 있습니다. "
                    + "다른 주소를 사용하거나 해당 이메일을 받지 못하면 가입 이메일 인증을 진행합니다. "
                    + "응답은 userUuid와 PENDING_REGISTRATION 상태이며, 세션 토큰은 이후 소셜 로그인에서 발급합니다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "가입 계정 생성", useReturnTypeSchema = true),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                description = "INVALID_SOCIAL_SIGNUP_TOKEN, INVALID_EMAIL_VERIFICATION_TOKEN, VALIDATION_FAILED 또는 INVALID_REQUEST"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "EMAIL_ALREADY_USED",
                content = @Content(mediaType = "application/json", schema = @Schema(implementation = SignupErrorResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "SERVICE_UNAVAILABLE")
    })
    ResponseEntity<ApiResponse<SignupResponse>> signup(@Valid @RequestBody SocialSignupRequest request);
}
