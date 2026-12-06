package com.nirvana.auth.common.web;

/**
 * Gateway 내부 토큰으로 확인한 사찰 운영자(OPERATOR). 컨트롤러 인자로 받으면 {@link AuthenticatedUserArgumentResolver}가 채운다.
 * 역할과 소속 사찰은 담지 않는다. 필요하면 Member에서 최신 값을 조회한다(AUTH-34).
 *
 * @param operatorUuid X-User-Id: 운영자 계정 UUID
 * @param sessionId    X-Session-Id: 요청한 브라우저의 로그인 세션(JWT sid). 없거나 형식이 틀리면 null
 */
public record AuthenticatedOperator(String operatorUuid, String sessionId) {
}
