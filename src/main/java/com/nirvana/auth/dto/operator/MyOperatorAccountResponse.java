package com.nirvana.auth.dto.operator;

import com.nirvana.auth.domain.OperatorAccount;

/**
 * 운영자 내 계정 조회 응답 (AUTH-103). 계정 정보와 이름만 담는다. 역할·소속 사찰은 Member가 가진다(AUTH-34).
 */
public record MyOperatorAccountResponse(
        String operatorUuid,
        String email,
        String name,
        String status
) {

    public static MyOperatorAccountResponse from(OperatorAccount account) {
        return new MyOperatorAccountResponse(account.getUuid(), account.getEmail(), account.getName(),
                account.getStatus().name());
    }
}
