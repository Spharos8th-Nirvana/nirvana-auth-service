package com.nirvana.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.LoggingProducerListener;
import org.springframework.kafka.support.ProducerListener;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(OutputCaptureExtension.class)
class KafkaProducerLoggingConfigurationTest {
    @Test
    void logsSendFailureWithoutKeyPayloadOrExceptionMessage(CapturedOutput output) {
        var listener = new KafkaProducerLoggingConfiguration().kafkaProducerListener();
        var record = new ProducerRecord<Object, Object>("auth-events", 2, "record-key", "private-payload");

        listener.onError(record, null, new TimeoutException("private-exception-message"));

        assertThat(output.getAll())
                .contains("topic=auth-events partition=2 errorType=TimeoutException")
                .doesNotContain("record-key", "private-payload", "private-exception-message");
    }

    @Test
    void replacesDefaultLoggingProducerListenerOfKafkaTemplate() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(KafkaAutoConfiguration.class))
                .withUserConfiguration(KafkaProducerLoggingConfiguration.class)
                .run(context -> {
                    assertThat(context).doesNotHaveBean(LoggingProducerListener.class);
                    Object listener = ReflectionTestUtils.getField(context.getBean(KafkaTemplate.class),
                            "producerListener");
                    assertThat(listener).isSameAs(context.getBean(ProducerListener.class))
                            .isNotInstanceOf(LoggingProducerListener.class);
                });
    }
}