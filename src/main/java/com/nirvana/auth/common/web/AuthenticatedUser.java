package com.nirvana.auth.common.web;

/**
 * Gateway 내부 토큰으로 확인한 일반 회원(USER). 컨트롤러 인자로 받으면 {@link AuthenticatedUserArgumentResolver}가 채운다.
 *
 * @param userUuid  X-User-Id: 계정 UUID
 * @param sessionId X-Session-Id: 요청한 브라우저의 로그인 세션(JWT sid). Gateway가 넘기지 않았거나 형식이 틀리면 null
 */
public record AuthenticatedUser(String userUuid, String sessionId) {
}
