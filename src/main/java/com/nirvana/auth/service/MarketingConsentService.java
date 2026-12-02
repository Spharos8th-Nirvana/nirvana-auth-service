package com.nirvana.auth.service;

import com.nirvana.auth.domain.MarketingConsent;
import com.nirvana.auth.domain.OutboxEvent;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.event.EventEnvelope;
import com.nirvana.auth.dto.event.MarketingConsentChanged;
import com.nirvana.auth.repository.MarketingConsentRepository;
import com.nirvana.auth.repository.OutboxEventRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** 마케팅 수신 동의 원본(marketingConsents)을 바꾸고, 바뀔 때마다 Notification 사본용 이벤트를 outbox에 쌓는다. */
@Service
@RequiredArgsConstructor
public class MarketingConsentService {
    private final MarketingConsentRepository consents;
    private final OutboxEventRepository outbox;
    private final ObjectMapper json;

    /** 가입 때 선택한 동의를 계정과 같은 트랜잭션에서 저장하고 MarketingConsentChanged를 쌓는다 (AUTH-89~91). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordSignup(UserAccount account, boolean emailAllowed, boolean smsAllowed, LocalDateTime now) {
        MarketingConsent consent = consents.saveAndFlush(
                MarketingConsent.atSignup(account, emailAllowed, smsAllowed, now));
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
