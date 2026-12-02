package com.nirvana.auth.dto.account;

import com.nirvana.auth.dto.PhoneNumberPolicy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 내 계정 정보 변경 요청 (AUTH-73, 결정 38). 휴대전화와 성별을 통째로 교체한다.
 * gender를 보내지 않거나 null이면 미입력으로 저장한다. 휴대전화는 국내 번호만 받는다(AUTH-95, 결정 36).
 */
public record UpdateMyAccountRequest(
        @NotBlank @Pattern(regexp = PhoneNumberPolicy.PATTERN, message = PhoneNumberPolicy.MESSAGE) String phone,
        Gender gender
) {

    public enum Gender {
        MALE, FEMALE
    }
}
