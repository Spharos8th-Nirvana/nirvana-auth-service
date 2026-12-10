package com.nirvana.auth.integration;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.ProducerListener;

@Slf4j
@Configuration(proxyBeanMethods = false)
class KafkaProducerLoggingConfiguration {
    @Bean
    ProducerListener<Object, Object> kafkaProducerListener() {
        return new ProducerListener<>() {
            @Override
            public void onError(ProducerRecord<Object, Object> record, RecordMetadata metadata, Exception exception) {
                log.warn("Kafka send failed. topic={} partition={} errorType={}",
                        record.topic(), record.partition(), exception.getClass().getSimpleName());
            }
        };
    }
}