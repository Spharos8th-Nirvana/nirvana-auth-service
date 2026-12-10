package com.nirvana.auth.repository;

import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.dto.admin.AdminMemberRestrictionRequest;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MemberRestrictionHistoryRepository {

    private final JdbcClient jdbc;

    public void record(UUID userUuid, UUID adminUuid, Status previous, Status next,
                       AdminMemberRestrictionRequest request, LocalDateTime changedAt) {
        jdbc.sql("""
                insert into userRestrictionHistory
                    (userUuid, adminUuid, previousStatus, nextStatus, reason, memo, createdAt)
                values (:userUuid, :adminUuid, :previousStatus, :nextStatus, :reason, :memo, :createdAt)
                """)
                .param("userUuid", userUuid.toString()).param("adminUuid", adminUuid.toString())
                .param("previousStatus", previous.name()).param("nextStatus", next.name())
                .param("reason", request.reason()).param("memo", request.memo()).param("createdAt", changedAt)
                .update();
    }
}
