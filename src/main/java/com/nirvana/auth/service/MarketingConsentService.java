package com.nirvana.auth.service;

import com.nirvana.auth.domain.MarketingConsent;
import com.nirvana.auth.domain.OutboxEvent;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.account.MarketingConsentResponse;
import com.nirvana.auth.dto.event.EventEnvelope;
import com.nirvana.auth.dto.event.MarketingConsentChanged;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.MarketingConsentRepository;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** 마케팅 수신 동의 원본(marketingConsents)을 바꾸고, 바뀔 때마다 Notification 사본용 이벤트를 outbox에 쌓는다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MarketingConsentService {
    private final MarketingConsentRepository consents;
    private final UserAccountRepository accounts;
    private final OutboxEventRepository outbox;
    private final ObjectMapper json;

    /** 가입 때 선택한 동의를 계정과 같은 트랜잭션에서 저장하고 MarketingConsentChanged를 쌓는다 (AUTH-89~91). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordSignup(UserAccount account, boolean emailAllowed, boolean smsAllowed, LocalDateTime now) {
        MarketingConsent consent = consents.saveAndFlush(
                MarketingConsent.atSignup(account, emailAllowed, smsAllowed, now));
        appendChanged(account.getUuid(), consent, now);
    }

    /** 내 마케팅 수신 동의 (AUTH-92). 계정이 없거나 탈퇴 완료면 401 UNAUTHORIZED. */
    public MarketingConsentResponse get(String userUuid) {
        requireAccount(accounts.findByUuid(userUuid));
        return consents.findByUserUuid(userUuid)
                .map(MarketingConsentResponse::from)
                .orElse(MarketingConsentResponse.NONE);
    }

    /**
     * 보낸 항목만 바꾼다 (AUTH-92). 값이 실제로 바뀐 경우에만 version을 올리고 MarketingConsentChanged를 쌓는다.
     * 동의 행이 없는 계정(동의 저장 도입 전 가입)은 모두 거부인 행을 만든 뒤 반영한다.
     */
    @Transactional(timeout = 10)
    public MarketingConsentResponse change(String userUuid, Boolean emailAllowed, Boolean smsAllowed) {
        // The account row exists even for members who do not have a consent row yet.
        UserAccount account = requireAccount(accounts.findByUuidForUpdate(userUuid));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        MarketingConsent consent = consents.findByUserUuidForUpdate(userUuid)
                .orElseGet(() -> consents.saveAndFlush(MarketingConsent.atSignup(account, false, false, now)));
        if (consent.change(emailAllowed, smsAllowed, now)) {
            consents.saveAndFlush(consent);
            appendChanged(userUuid, consent, now);
        }
        return MarketingConsentResponse.from(consent);
    }

    private UserAccount requireAccount(Optional<UserAccount> account) {
        return account
                .filter(found -> found.getStatus() != UserAccount.Status.WITHDRAWN)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void revokeForWithdrawal(UserAccount account, LocalDateTime now) {
        MarketingConsent consent = consents.findByUserUuidForUpdate(account.getUuid())
                .orElseGet(() -> consents.saveAndFlush(MarketingConsent.atSignup(account, false, false, now)));
        if (consent.change(false, false, now)) {
            consents.saveAndFlush(consent);
        }
        appendChanged(account.getUuid(), consent, now);
    }

    private void appendChanged(String userUuid, MarketingConsent consent, LocalDateTime now) {
        var event = EventEnvelope.of(MarketingConsentChanged.TYPE, MarketingConsentChanged.SCHEMA_VERSION,
                now.toInstant(ZoneOffset.UTC), new MarketingConsentChanged(userUuid, consent.isEmailAllowed(),
                        consent.isSmsAllowed(), consent.getVersion()));
        outbox.save(new OutboxEvent(event.eventId(), "USER", userUuid, event.eventType(),
                json.writeValueAsString(event), now));
    }
}
