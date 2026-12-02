package com.nirvana.auth.repository;

import com.nirvana.auth.domain.MarketingConsent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarketingConsentRepository extends JpaRepository<MarketingConsent, Long> {
}
