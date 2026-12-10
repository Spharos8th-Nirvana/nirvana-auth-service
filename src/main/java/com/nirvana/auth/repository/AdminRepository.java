package com.nirvana.auth.repository;

import com.nirvana.auth.domain.Admin;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminRepository extends JpaRepository<Admin, Long> {
    /** 삭제되지 않은 관리자만 찾는다. */
    Optional<Admin> findByEmailAndDeletedAtIsNull(String email);

    Page<Admin> findAllByDeletedAtIsNull(Pageable pageable);
}
