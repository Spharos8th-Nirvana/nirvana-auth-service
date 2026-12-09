package com.nirvana.auth.integration;

import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer.HeaderNames.HeadersToAdd;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.KafkaUtils;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;
import org.springframework.util.backoff.ExponentialBackOff;

@Slf4j
@Configuration(proxyBeanMethods = false)
class KafkaConsumerErrorConfiguration {
    private static final long MAX_RETRY_DELAY_MS = 600_000;

    @Bean
    DefaultErrorHandler kafkaConsumerErrorHandler(KafkaTemplate<String, String> kafka) {
        var deadLetters = new DeadLetterPublishingRecoverer(kafka,
                (record, exception) -> deadLetterPartition(record, KafkaUtils.getConsumerGroupId()));
        // A missing destination partition must fail the send instead of falling back to another partition.
        deadLetters.setVerifyPartition(false);
        deadLetters.setFailIfSendResultIsError(true);
        deadLetters.excludeHeader(HeadersToAdd.EX_MSG, HeadersToAdd.EX_STACKTRACE);

        var handler = new DefaultErrorHandler((record, exception) -> {
            deadLetters.accept(record, exception);
            if (isInvalidEvent(exception)) {
                log.warn("Invalid Kafka event sent to DLT. topic={} partition={} offset={}",
                        record.topic(), record.partition(), record.offset());
            } else {
                log.error("Kafka processing failed; event sent to DLT. topic={} partition={} offset={}",
                        record.topic(), record.partition(), record.offset());
            }
        }, retryBackOff());
        handler.addNotRetryableExceptions(InvalidKafkaEventException.class);
        handler.setResetStateOnExceptionChange(false);
        return handler;
    }

    static TopicPartition deadLetterPartition(ConsumerRecord<?, ?> record, String groupId) {
        return new TopicPartition("nirvana.dlt." + Objects.requireNonNull(groupId), record.partition());
    }

    static BackOff retryBackOff() {
        var exponential = new ExponentialBackOff(1_000, 2.0);
        exponential.setMaxInterval(60_000);
        return () -> {
            BackOffExecution execution = exponential.start();
            return new BackOffExecution() {
                private long remaining = MAX_RETRY_DELAY_MS;

                @Override
                public long nextBackOff() {
                    if (remaining == 0) {
                        return STOP;
                    }
                    long delay = Math.min(execution.nextBackOff(), remaining);
                    remaining -= delay;
                    return delay;
                }
            };
        };
    }

    private static boolean isInvalidEvent(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof InvalidKafkaEventException) {
                return true;
            }
        }
        return false;
    }
}