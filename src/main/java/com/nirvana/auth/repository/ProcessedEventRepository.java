package com.nirvana.auth.repository;

import com.nirvana.auth.domain.ProcessedEvent;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
    /**
     * 처음 보는 이벤트면 기록하고 1, 이미 기록된 이벤트면 0을 돌려준다.
     * 같은 트랜잭션의 업무 반영과 함께 커밋해야 한 번만 반영된다.
     */
    @Modifying
    @Query(value = """
            insert ignore into processedEvents (eventId, eventType, processedAt)
            values (:eventId, :eventType, :processedAt)
            """, nativeQuery = true)
    int markProcessed(@Param("eventId") String eventId, @Param("eventType") String eventType,
                      @Param("processedAt") LocalDateTime processedAt);
}
