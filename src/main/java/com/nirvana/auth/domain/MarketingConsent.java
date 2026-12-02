package com.nirvana.auth.domain;

import java.time.LocalDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 일반 회원의 마케팅 수신 동의 원본 (AUTH-90·91). 계정마다 한 행이고, Notification은 이벤트로 사본을 만든다. */
@Entity
@Table(name = "marketingConsents")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MarketingConsent {

    @Id
    @Getter(AccessLevel.NONE)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter(AccessLevel.NONE)
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "userId", nullable = false, updatable = false)
    private UserAccount account;

    @Column(nullable = false)
    private boolean emailAllowed;

    @Column(nullable = false)
    private boolean smsAllowed;

    /** 마지막 이메일 수신 동의 시각. 동의한 적이 없으면 NULL. */
    private LocalDateTime emailConsentedAt;

    /** 마지막 SMS 수신 동의 시각. 동의한 적이 없으면 NULL. */
    private LocalDateTime smsConsentedAt;

    /** 낙관적 잠금 겸 MarketingConsentChanged의 sourceVersion. */
    @Version
    @Column(nullable = false)
    private int version;

    /** 가입 때 선택한 동의를 저장한다. 동의한 항목만 동의 시각을 남긴다. */
    public static MarketingConsent atSignup(UserAccount account, boolean emailAllowed, boolean smsAllowed,
                                            LocalDateTime agreedAt) {
        Objects.requireNonNull(agreedAt, "agreedAt");
        MarketingConsent consent = new MarketingConsent();
        consent.account = Objects.requireNonNull(account, "account");
        consent.emailAllowed = emailAllowed;
        consent.smsAllowed = smsAllowed;
        consent.emailConsentedAt = emailAllowed ? agreedAt : null;
        consent.smsConsentedAt = smsAllowed ? agreedAt : null;
        return consent;
    }

    /**
     * 보낸 항목만 바꾼다 (AUTH-92). null인 항목은 그대로 두고, 거부에서 동의로 바뀐 항목만 동의 시각을 갱신한다.
     * 동의를 철회해도 마지막 동의 시각은 남긴다.
     *
     * @return 동의 값이 하나라도 바뀌었으면 true
     */
    public boolean change(Boolean emailAllowed, Boolean smsAllowed, LocalDateTime now) {
        Objects.requireNonNull(now, "now");
        boolean changed = false;
        if (emailAllowed != null && emailAllowed != this.emailAllowed) {
            this.emailAllowed = emailAllowed;
            this.emailConsentedAt = emailAllowed ? now : emailConsentedAt;
            changed = true;
        }
        if (smsAllowed != null && smsAllowed != this.smsAllowed) {
            this.smsAllowed = smsAllowed;
            this.smsConsentedAt = smsAllowed ? now : smsConsentedAt;
            changed = true;
        }
        return changed;
    }
}
