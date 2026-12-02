package com.nirvana.auth.dto.account;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.constraints.AssertTrue;

/** 마케팅 수신 동의 변경 요청 (AUTH-92). 보낸 항목만 바꾸며, 둘 중 하나 이상은 보내야 한다. */
public record ChangeMarketingConsentRequest(Boolean emailAllowed, Boolean smsAllowed) {

    @JsonIgnore
    @AssertTrue(message = "emailAllowed, smsAllowed 중 하나 이상을 입력해주세요.")
    public boolean isAnyConsentPresent() {
        return emailAllowed != null || smsAllowed != null;
    }
}
