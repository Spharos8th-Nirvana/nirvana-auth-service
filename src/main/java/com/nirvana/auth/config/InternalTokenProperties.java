package com.nirvana.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 내부 인증 공유 시크릿(X-Internal-Token) 설정 (AUTH-36, 결정 34).
 * 모든 서비스가 같은 환경변수 INTERNAL_TOKEN_SECRET을 쓰며 config-repo에 올리지 않는다.
 * 비어 있으면 기동은 하지만 로그인이 필요한 API는 모두 401이고, 32자보다 짧으면 기동하지 않는다.
 *
 * @param secret Gateway·서비스 간 호출이 X-Internal-Token에 담아 보내는 공유 시크릿
 */
@ConfigurationProperties(prefix = "auth.internal-token")
public record InternalTokenProperties(
        String secret
) {
}
