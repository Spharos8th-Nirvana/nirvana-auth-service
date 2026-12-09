package com.nirvana.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ListenerExecutionFailedException;
import org.springframework.kafka.support.KafkaUtils;
import org.springframework.kafka.support.SendResult;
import org.springframework.util.backoff.BackOffExecution;

class KafkaConsumerErrorConfigurationTest {
    @Test
    void capsRetryIntervalsAndTotalDelay() {
        var execution = KafkaConsumerErrorConfiguration.retryBackOff().start();
        var delays = new ArrayList<Long>();
        for (long delay = execution.nextBackOff(); delay != BackOffExecution.STOP; delay = execution.nextBackOff()) {
            delays.add(delay);
        }

        assertThat(delays).startsWith(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 32_000L, 60_000L);
        assertThat(delays).allMatch(delay -> delay > 0 && delay <= 60_000L);
        assertThat(delays.stream().mapToLong(Long::longValue).sum()).isEqualTo(600_000L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsInvalidRecordToGroupDltOnFirstFailure() {
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        ProducerFactory<String, String> factory = mock(ProducerFactory.class);
        when(kafka.getProducerFactory()).thenReturn(factory);
        when(factory.getConfigurationProperties()).thenReturn(Map.of());
        when(kafka.send(any(ProducerRecord.class))).thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        var handler = new KafkaConsumerErrorConfiguration().kafkaConsumerErrorHandler(kafka);
        var record = new ConsumerRecord<>("source", 2, 5L, "key", "broken");
        var failure = new ListenerExecutionFailedException("listener failure", new InvalidKafkaEventException());

        KafkaUtils.setConsumerGroupId("auth-test");
        try {
            assertThat(handler.handleOne(failure, record, null, null)).isTrue();
        } finally {
            KafkaUtils.clearConsumerGroupId();
        }

        ArgumentCaptor<ProducerRecord<String, String>> sent = ArgumentCaptor.captor();
        verify(kafka).send(sent.capture());
        var recovered = sent.getValue();
        assertThat(new TopicPartition(recovered.topic(), recovered.partition()))
                .isEqualTo(new TopicPartition("nirvana.dlt.auth-test", 2));
        assertThat(recovered.key()).isEqualTo("key");
        assertThat(recovered.value()).isEqualTo("broken");
    }
}