package com.nirvana.auth.domain;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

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

/** 사찰 운영자 계정 (AUTH-22·62). 역할과 소속 사찰은 Member가 가진다(AUTH-34). */
@Entity
@Table(name = "operatorAccounts")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OperatorAccount {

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
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    public static OperatorAccount pendingApproval(String email, String passwordHash) {
        return create(UUID.randomUUID().toString(), email, passwordHash, Status.PENDING_APPROVAL);
    }

    /**
     * OWNER가 만드는 직원 계정 (AUTH-65·66). 심사 없이 바로 로그인할 수 있다(AUTH-67).
     * uuid는 멱등 재시도에서 같은 계정을 알아보도록 호출한 쪽이 정한다.
     */
    public static OperatorAccount staff(String uuid, String email, String passwordHash) {
        return create(Objects.requireNonNull(uuid, "uuid"), email, passwordHash, Status.ACTIVE);
    }

    private static OperatorAccount create(String uuid, String email, String passwordHash, Status status) {
        var account = new OperatorAccount();
        account.uuid = uuid;
        account.email = Objects.requireNonNull(email, "email");
        account.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        account.status = status;
        return account;
    }

    /** 새 비밀번호 해시로 바꾼다. 권한 확인과 정책 검증은 호출한 쪽이 한다. */
    public void changePasswordHash(String passwordHash) {
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
    }

    /** 로그인 이메일을 바꾼다 (AUTH-105). 인증·중복 확인은 호출한 쪽이 한다. */
    public void changeEmail(String email) {
        this.email = Objects.requireNonNull(email, "email");
    }

    /** 로그인 비밀번호 해시. 운영자는 항상 비밀번호가 있지만 공통 로그인 흐름에 맞춰 Optional로 준다. */
    public Optional<String> passwordHash() {
        return Optional.ofNullable(passwordHash);
    }

    public enum Status {
        /** 사업자 수동 심사 대기. 로그인을 막는다(AUTH-62). */
        PENDING_APPROVAL,
        ACTIVE,
        INACTIVE,
        SUSPENDED
    }
}
