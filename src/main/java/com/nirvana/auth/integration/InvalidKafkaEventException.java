package com.nirvana.auth.integration;

final class InvalidKafkaEventException extends RuntimeException {
    InvalidKafkaEventException() {
        super("Invalid Kafka event format");
    }
}