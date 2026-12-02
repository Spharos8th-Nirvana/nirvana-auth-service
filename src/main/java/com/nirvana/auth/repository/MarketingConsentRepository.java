package com.nirvana.auth.repository;

import com.nirvana.auth.domain.MarketingConsent;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MarketingConsentRepository extends JpaRepository<MarketingConsent, Long> {
    @Query("select c from MarketingConsent c where c.account.uuid = :userUuid")
    Optional<MarketingConsent> findByUserUuid(@Param("userUuid") String userUuid);

    /** 동의 변경용. 같은 회원의 동시 변경이 version 충돌 없이 차례로 반영되도록 행을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from MarketingConsent c where c.account.uuid = :userUuid")
    Optional<MarketingConsent> findByUserUuidForUpdate(@Param("userUuid") String userUuid);
}
