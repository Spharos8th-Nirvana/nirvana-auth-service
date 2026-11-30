package com.nirvana.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Gateway가 서명한 내부 토큰(X-Internal-Token) 검증 설정 (AUTH-36·100).
 * 공개키는 config-repo로 배포한다. 비어 있으면 기동은 하지만 로그인이 필요한 API는 모두 401이다.
 *
 * @param audience         이 서비스의 Eureka 이름. 토큰 aud와 같아야 한다
 * @param gatewayKeyId     Gateway 서명 키의 kid
 * @param gatewayPublicKey Gateway 공개키(X.509 PEM)
 */
@ConfigurationProperties(prefix = "auth.internal-token")
public record InternalTokenProperties(
        String audience,
        String gatewayKeyId,
        String gatewayPublicKey
) {
}
