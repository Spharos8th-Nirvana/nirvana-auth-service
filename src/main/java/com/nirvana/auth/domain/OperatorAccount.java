package com.nirvana.auth.domain;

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
        var account = new OperatorAccount();
        account.uuid = UUID.randomUUID().toString();
        account.email = email;
        account.passwordHash = passwordHash;
        account.status = Status.PENDING_APPROVAL;
        return account;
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
