package com.nirvana.auth.domain;

import java.time.LocalDateTime;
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
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "userAccounts")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter
    @Column(nullable = false, length = 36)
    private String uuid;

    @Getter
    @Column
    private String email;

    @Column(name = "password")
    private String passwordHash;

    @Getter
    @Column(nullable = false, length = 20)
    private String phone;

    @Getter
    @Enumerated(EnumType.STRING)
    private Gender gender;

    @Getter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SignupType signupType;

    @Getter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Getter
    @Column(nullable = false)
    private LocalDateTime requiredTermsAgreedAt;

    @Getter
    private LocalDateTime withdrawalRequestedAt;

    private LocalDateTime withdrawnAt;

    @Column(insertable = false, updatable = false, length = 255)
    private String emailActive;

    @Builder(builderMethodName = "generalBuilder")
    public static UserAccount general(
            String email,
            String passwordHash,
            String phone,
            Gender gender,
            LocalDateTime requiredTermsAgreedAt
    ) {
        UserAccount account = new UserAccount();
        account.uuid = UUID.randomUUID().toString();
        account.email = Objects.requireNonNull(email, "email");
        account.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        account.phone = Objects.requireNonNull(phone, "phone");
        account.gender = gender;
        account.requiredTermsAgreedAt =
                Objects.requireNonNull(requiredTermsAgreedAt, "requiredTermsAgreedAt");
        account.signupType = SignupType.GENERAL;
        account.status = Status.PENDING_REGISTRATION;
        return account;
    }

    /** 새 비밀번호 해시로 바꾼다. 현재 비밀번호 확인과 정책 검증은 호출한 쪽이 한다. */
    public void changePasswordHash(String passwordHash) {
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
    }

    /** 휴대전화와 성별을 통째로 바꾼다 (AUTH-73, 결정 38). gender가 null이면 미입력으로 저장한다. */
    public void changeContact(String phone, Gender gender) {
        this.phone = Objects.requireNonNull(phone, "phone");
        this.gender = gender;
    }

    public void requestWithdrawal(LocalDateTime requestedAt) {
        status = Status.WITHDRAWN_PENDING;
        withdrawalRequestedAt = Objects.requireNonNull(requestedAt, "requestedAt");
    }

    public void cancelWithdrawal() {
        status = Status.ACTIVE;
        withdrawalRequestedAt = null;
    }

    public void completeWithdrawal(LocalDateTime now) {
        withdrawnAt = Objects.requireNonNull(now, "now");
        status = Status.WITHDRAWN;
        email = null;
        passwordHash = null;
        phone = "";
        gender = null;
    }

    /** 로그인 비밀번호 해시. 소셜 전용 계정은 비어 있다. */
    public Optional<String> passwordHash() {
        return Optional.ofNullable(passwordHash);
    }

    /** 선택 입력. 입력하지 않으면 NULL로 저장한다 (AUTH-03). */
    public enum Gender {
        MALE, FEMALE
    }

    public enum SignupType {
        GENERAL, SOCIAL
    }

    public enum Status {
        ACTIVE, INACTIVE, SUSPENDED, WITHDRAWN_PENDING, WITHDRAWN, PENDING_REGISTRATION
    }
}
