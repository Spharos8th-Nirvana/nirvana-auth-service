package com.nirvana.auth.integration;

import com.nirvana.auth.domain.OutboxEvent;
import com.nirvana.auth.dto.event.MarketingConsentChanged;
import com.nirvana.auth.dto.event.ProfileCreationRequested;
import com.nirvana.auth.repository.OutboxEventRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** outboxEvents에 쌓인 이벤트를 eventType마다 정한 토픽으로 Kafka에 보낸다. 파티션 키는 aggregateUuid다. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "auth.outbox", name = "publishing-enabled", matchIfMissing = true)
@EnableScheduling
@Slf4j
class OutboxPublisher {
    private static final int BATCH_SIZE = 20;
    private final OutboxEventRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transaction;
    private final Map<String, String> topics;

    OutboxPublisher(OutboxEventRepository outbox, KafkaTemplate<String, String> kafka,
                    PlatformTransactionManager manager,
                    @Value("${auth.outbox.profile-topic}") String profileTopic,
                    @Value("${auth.outbox.marketing-consent-topic}") String marketingConsentTopic,
                    @Value("${auth.owner-signup.document-request-topic}") String documentRequestTopic,
                    @Value("${auth.owner-signup.review-request-topic}") String reviewRequestTopic) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.topics = Map.of(ProfileCreationRequested.TYPE, profileTopic,
                MarketingConsentChanged.TYPE, marketingConsentTopic,
                "OperatorDocumentRegistrationRequested", documentRequestTopic,
                "OwnerReviewRequested", reviewRequestTopic);
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    @Scheduled(fixedDelayString = "${auth.outbox.publish-interval-ms}")
    void publishPending() {
        topics.forEach(this::publishPending);
    }

    private void publishPending(String eventType, String topic) {
        for (int i = 0; i < BATCH_SIZE; i++) {
            if (!Boolean.TRUE.equals(transaction.execute(status -> outbox
                    .lockNextPending(eventType, LocalDateTime.now(ZoneOffset.UTC))
                    .map(event -> publish(topic, event))
                    .orElse(false)))) {
                return;
            }
        }
    }

    private boolean publish(String topic, OutboxEvent event) {
        try {
            kafka.send(topic, event.getAggregateUuid(), event.getPayload()).get(6, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Outbox publishing interrupted", exception);
        } catch (ExecutionException | TimeoutException | RuntimeException exception) {
            String errorType = exception.getClass().getSimpleName();
            if (event.recordPublishFailure(LocalDateTime.now(ZoneOffset.UTC), errorType)) {
                log.error("Outbox publishing exhausted retries: eventId={}, topic={}, errorType={}",
                        event.getEventId(), topic, errorType);
            }
            return false;
        }
        event.markPublished(LocalDateTime.now(ZoneOffset.UTC));
        return true;
    }
}
