package com.nirvana.auth.dto.account;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import com.nirvana.auth.domain.MarketingConsent;

/** 마케팅 수신 동의 조회·변경 응답 (AUTH-92). 동의 시각은 UTC이고, 동의한 적이 없으면 null이다. */
public record MarketingConsentResponse(
        boolean emailAllowed,
        boolean smsAllowed,
        Instant emailConsentedAt,
        Instant smsConsentedAt
) {
    /** 동의 행이 없는 계정(동의 저장 도입 전 가입)은 모두 거부로 본다. */
    public static final MarketingConsentResponse NONE = new MarketingConsentResponse(false, false, null, null);

    public static MarketingConsentResponse from(MarketingConsent consent) {
        return new MarketingConsentResponse(consent.isEmailAllowed(), consent.isSmsAllowed(),
                utc(consent.getEmailConsentedAt()), utc(consent.getSmsConsentedAt()));
    }

    private static Instant utc(LocalDateTime time) {
        return time == null ? null : time.toInstant(ZoneOffset.UTC);
    }
}
