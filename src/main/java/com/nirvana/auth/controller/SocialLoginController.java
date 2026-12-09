package com.nirvana.auth.controller;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.signup.SignupResponse;
import com.nirvana.auth.dto.social.SocialCallbackRequest;
import com.nirvana.auth.dto.social.SocialSignupRequest;
import com.nirvana.auth.service.SocialLoginService;
import com.nirvana.auth.service.SocialSignupService;
import com.nirvana.internalauth.PublicAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@PublicAccess
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class SocialLoginController implements SocialLoginApi {

    private final SocialLoginService login;
    private final SocialSignupService signup;

    @Override
    @GetMapping("/social/{provider}/authorize")
    public ResponseEntity<Void> authorize(@PathVariable("provider") SocialProvider provider,
            @RequestParam("browserChallenge") String browserChallenge) {
        var location = login.authorize(provider, browserChallenge);
        return ResponseEntity.status(HttpStatus.FOUND).location(location).cacheControl(CacheControl.noStore()).build();
    }

    @Override
    @PostMapping("/social/{provider}/callback")
    public ResponseEntity<ApiResponse<Object>> callback(@PathVariable("provider") SocialProvider provider,
            SocialCallbackRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.ok(login.callback(provider, request)));
    }

    @Override
    @PostMapping("/signup/social")
    public ResponseEntity<ApiResponse<SignupResponse>> signup(SocialSignupRequest request) {
        var result = signup.signup(request.socialSignupToken(), request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.ok(SignupResponse.from(result)));
    }
}
