package com.nirvana.auth.repository;

import com.nirvana.auth.domain.OwnerApplication;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface OwnerApplicationRepository extends JpaRepository<OwnerApplication, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OwnerApplication> findByApplicationUuid(String applicationUuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OwnerApplication> findByOperatorUuid(String operatorUuid);

    Optional<OwnerApplication> findByApplicationUuidAndStatusToken(String applicationUuid, String statusToken);
}
