package com.nirvana.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 소비한 이벤트의 멱등 키. 기록은 {@code ProcessedEventRepository.markProcessed}로만 한다. */
@Entity
@Table(name = "processedEvents")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProcessedEvent {
    @Id
    @Column(length = 36)
    private String eventId;

    @Column(nullable = false, length = 80)
    private String eventType;

    @Column(nullable = false)
    private LocalDateTime processedAt;
}
