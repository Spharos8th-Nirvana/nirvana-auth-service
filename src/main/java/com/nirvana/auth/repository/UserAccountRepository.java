package com.nirvana.auth.repository;

import com.nirvana.auth.domain.UserAccount;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUuid(String uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from UserAccount a where a.uuid = :uuid")
    Optional<UserAccount> findByUuidForUpdate(@Param("uuid") String uuid);

    Optional<UserAccount> findByEmailActive(String email);

    boolean existsByEmailActive(String email);

    long countByStatusAndRequiredTermsAgreedAtBefore(UserAccount.Status status, LocalDateTime cutoff);

    @Modifying
    @Query("update UserAccount a set a.status = :next where a.uuid = :uuid and a.status = :current")
    int updateStatus(@Param("uuid") String uuid, @Param("current") UserAccount.Status current,
                     @Param("next") UserAccount.Status next);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from UserAccount a where a.emailActive = :email")
    Optional<UserAccount> findByEmailActiveForUpdate(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select a from UserAccount a where a.emailActive = :email")
    Optional<UserAccount> findByEmailActiveForSession(@Param("email") String email);
}
