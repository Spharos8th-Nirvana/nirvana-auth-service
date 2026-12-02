package com.nirvana.auth.common.web;

/**
 * Gateway 내부 토큰으로 확인한 일반 회원(USER). 컨트롤러 인자로 받으면 {@link AuthenticatedUserArgumentResolver}가 채운다.
 */
public record AuthenticatedUser(String userUuid) {
}
