package com.nirvana.auth.domain;

/**
 * JWT accountType 클레임 값 (AUTH-33). 운영자 역할·관리자 역할은 토큰에 넣지 않는다 (AUTH-34).
 */
public enum AccountType {
    USER, OPERATOR, ADMIN
}
