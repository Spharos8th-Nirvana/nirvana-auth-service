package com.nirvana.auth.dto.account;

import java.time.Instant;

/**
 * 내 계정 조회 응답 (AUTH-71). gender는 가입할 때 선택하지 않았으면 null이다(결정 5).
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
        return new MyAccountResponse(account.uuid(), account.email(), account.phone(),
                account.gender() == null ? null : account.gender().name(),
                account.signupType().name(), account.status().name(), account.requiredTermsAgreedAt());
    }
}
