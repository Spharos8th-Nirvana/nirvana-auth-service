package com.nirvana.auth.dto.signup.email;

/** 가입 이메일 인증을 요청한 계정 유형 (AUTH-04·13). 중복 확인 대상과 인증번호·토큰 저장 위치를 나눈다. */
public enum SignupAccountType {
    /** 일반 회원 가입. userAccounts 기준으로 중복을 확인한다. */
    USER,
    /** 사찰 운영자(OWNER) 가입. operatorAccounts 기준으로 중복을 확인한다(AUTH-59). */
    OPERATOR
}
