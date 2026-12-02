package com.nirvana.auth.dto.account;

import java.time.Instant;

/**
 * 내 계정 조회 응답 (AUTH-71). gender는 계정에 성별 컬럼이 생기기 전까지 null이다(결정 5).
 */
public record MyAccountResponse(
        String userUuid,
        String email,
        String phone,
        String gender,
        String signupType,
        String status,
        Instant requiredTermsAgreedAt
) {

    public static MyAccountResponse from(AccountDetails account) {
        return new MyAccountResponse(account.uuid(), account.email(), account.phone(), null,
                account.signupType().name(), account.status().name(), account.requiredTermsAgreedAt());
    }
}
