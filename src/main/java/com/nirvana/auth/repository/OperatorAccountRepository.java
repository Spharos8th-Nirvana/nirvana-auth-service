package com.nirvana.auth.repository;

import com.nirvana.auth.domain.OperatorAccount;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OperatorAccountRepository extends JpaRepository<OperatorAccount, Long> {
    Optional<OperatorAccount> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from OperatorAccount a where a.email = :email")
    Optional<OperatorAccount> findByEmailForSession(@Param("email") String email);

    boolean existsByUuid(String uuid);

    Optional<OperatorAccount> findByUuid(String uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from OperatorAccount a where a.uuid = :uuid")
    Optional<OperatorAccount> findByUuidForUpdate(@Param("uuid") String uuid);

    @Modifying
    @Query("delete from OperatorAccount a where a.uuid = :uuid")
    int deleteByUuid(@Param("uuid") String uuid);

    @Modifying
    @Query("update OperatorAccount a set a.status = :next where a.uuid = :uuid and a.status = :current")
    int updateStatus(@Param("uuid") String uuid, @Param("current") OperatorAccount.Status current,
                     @Param("next") OperatorAccount.Status next);

    @Modifying
    @Query("delete from OperatorAccount a where a.uuid = :uuid and a.status = :status")
    int deleteByUuidAndStatus(@Param("uuid") String uuid, @Param("status") OperatorAccount.Status status);
}
