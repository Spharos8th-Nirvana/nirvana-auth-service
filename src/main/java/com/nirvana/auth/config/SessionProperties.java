package com.nirvana.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;

/**
 * 로그인 세션·Refresh Token 수명 (AUTH-37·40). Refresh는 재발급마다 refreshTokenTtl로 늘리되
 * 최초 로그인부터 maxLifetime을 넘기지 않는다.
 */
@Validated
@ConfigurationProperties(prefix = "auth.session")
public record SessionProperties(
        @NotNull Duration refreshTokenTtl,
        @NotNull Duration maxLifetime
) {
}
