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
    @Column(nullable = false)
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
        return create(email, Objects.requireNonNull(passwordHash, "passwordHash"), phone, gender,
                requiredTermsAgreedAt, SignupType.GENERAL);
    }

    public static UserAccount social(String email, String phone, Gender gender, LocalDateTime requiredTermsAgreedAt) {
        return create(email, null, phone, gender, requiredTermsAgreedAt, SignupType.SOCIAL);
    }

    private static UserAccount create(String email, String passwordHash, String phone, Gender gender,
            LocalDateTime requiredTermsAgreedAt, SignupType signupType) {
        UserAccount account = new UserAccount();
        account.uuid = UUID.randomUUID().toString();
        account.email = Objects.requireNonNull(email, "email");
        account.passwordHash = passwordHash;
        account.phone = Objects.requireNonNull(phone, "phone");
        account.gender = gender;
        account.requiredTermsAgreedAt =
                Objects.requireNonNull(requiredTermsAgreedAt, "requiredTermsAgreedAt");
        account.signupType = signupType;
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

    public void changeEmail(String email) {
        this.email = Objects.requireNonNull(email, "email");
    }

    /**
     * 탈퇴 완료(AUTH-81~83). UUID와 상태는 남겨 예약·결제 내역과 연결하고 개인정보는 지운다.
     * email은 NOT NULL이라 개인정보가 없는 고유값으로 덮어쓴다. WITHDRAWN이면 emailActive가 NULL이 되어 원래 이메일로 재가입할 수 있다(AUTH-85).
     */
    public void completeWithdrawal(LocalDateTime now) {
        withdrawnAt = Objects.requireNonNull(now, "now");
        status = Status.WITHDRAWN;
        email = anonymizedEmail(uuid);
        passwordHash = null;
        phone = "";
        gender = null;
    }

    static String anonymizedEmail(String uuid) {
        return "withdrawn-" + uuid + "@invalid.nirvana";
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
