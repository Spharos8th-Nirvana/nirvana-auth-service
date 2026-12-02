package com.nirvana.auth.repository;

import com.nirvana.auth.domain.OperatorAccount;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperatorAccountRepository extends JpaRepository<OperatorAccount, Long> {
    Optional<OperatorAccount> findByEmail(String email);
}
