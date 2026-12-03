package com.nirvana.auth.repository;

import com.nirvana.auth.domain.OperatorAccount;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OperatorAccountRepository extends JpaRepository<OperatorAccount, Long> {
    Optional<OperatorAccount> findByEmail(String email);

    @Modifying
    @Query("update OperatorAccount a set a.status = :next where a.uuid = :uuid and a.status = :current")
    int updateStatus(@Param("uuid") String uuid, @Param("current") OperatorAccount.Status current,
                     @Param("next") OperatorAccount.Status next);

    @Modifying
    @Query("delete from OperatorAccount a where a.uuid = :uuid and a.status = :status")
    int deleteByUuidAndStatus(@Param("uuid") String uuid, @Param("status") OperatorAccount.Status status);
}
