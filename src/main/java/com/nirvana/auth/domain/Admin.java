package com.nirvana.auth.domain;

import java.time.LocalDateTime;
import java.util.Optional;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 플랫폼 관리자 (AUTH-23·33). 배포 시 SQL로 시드하며 생성 API는 없다(결정 14). */
@Entity
@Table(name = "admins")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Admin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter
    @Column(nullable = false, length = 36)
    private String uuid;

    @Getter
    @Column(nullable = false)
    private String email;

    @Column(name = "password", nullable = false)
    private String passwordHash;

    @Getter
    @Column(nullable = false, length = 100)
    private String name;

    /** ADMIN·SUPER_ADMIN. 지금은 권한 차이가 없고 토큰에도 넣지 않는다(AUTH-33). */
    @Getter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Getter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Getter
    @Column(nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    /** 삭제 시각. 값이 있으면 없는 계정으로 본다. */
    private LocalDateTime deletedAt;

    /** 로그인 비밀번호 해시. 관리자는 항상 비밀번호가 있지만 공통 로그인 흐름에 맞춰 Optional로 준다. */
    public Optional<String> passwordHash() {
        return Optional.ofNullable(passwordHash);
    }

    public enum Role {
        ADMIN,
        SUPER_ADMIN
    }

    public enum Status {
        ACTIVE,
        INACTIVE,
        SUSPENDED
    }
}
