package com.nirvana.auth.dto.event;

/**
 * 마케팅 수신 동의가 저장·변경됐다는 이벤트의 payload (AUTH-91, NTF-052). Notification이 발송용 사본을 갱신하고,
 * sourceVersion(marketingConsents.version)이 저장된 값보다 낮으면 늦게 온 이벤트로 보고 무시한다.
 */
public record MarketingConsentChanged(String userUuid, boolean emailAllowed, boolean smsAllowed, long sourceVersion) {
    public static final String TYPE = "MarketingConsentChanged";
    public static final int SCHEMA_VERSION = 1;
}
