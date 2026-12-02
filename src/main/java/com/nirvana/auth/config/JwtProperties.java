package com.nirvana.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Access Token 서명 설정 (AUTH-40·41). 개인키는 환경변수로만 받고 레포·config-repo에 두지 않는다.
 * 값이 비어 있으면 애플리케이션이 기동하지 않는다.
 */
@Validated
@ConfigurationProperties(prefix = "auth.jwt")
public record JwtProperties(
        @NotBlank String issuer,
        @NotBlank String keyId,
        @NotBlank String privateKey,
        @NotNull Duration accessTokenTtl
) {

    @Override
    public String toString() {
        return "JwtProperties[issuer=" + issuer + ", keyId=" + keyId + ", accessTokenTtl=" + accessTokenTtl + "]";
    }
}
