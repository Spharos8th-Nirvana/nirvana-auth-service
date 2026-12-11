package com.nirvana.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "ownerApplications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OwnerApplication {
    @Id
    @Column(length = 36)
    private String applicationUuid;
    @Column(nullable = false, unique = true, length = 36)
    private String operatorUuid;
    @Column(nullable = false, length = 36)
    private String statusToken;
    @Column(nullable = false, length = 20)
    private String registrationType;
    @Column(nullable = false, length = 10)
    private String registrationNumber;
    @Column(nullable = false, length = 150)
    private String businessName;
    @Column(nullable = false, length = 100)
    private String representativeName;
    @Column(nullable = false)
    private LocalDate openingDate;
    @JdbcTypeCode(SqlTypes.JSON)
    private List<UUID> fileUuids;
    @Column(length = 36)
    private String approvalUuid;
    @Column(length = 80)
    private String reasonCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Status status;

    public OwnerApplication(String operatorUuid, String registrationType, String registrationNumber,
                            String businessName, String representativeName, LocalDate openingDate) {
        this.applicationUuid = UUID.randomUUID().toString();
        this.statusToken = UUID.randomUUID().toString();
        this.operatorUuid = operatorUuid;
        this.registrationType = registrationType;
        this.registrationNumber = registrationNumber;
        this.businessName = businessName;
        this.representativeName = representativeName;
        this.openingDate = openingDate;
        this.status = Status.PENDING_DOCUMENT;
    }

    public void documentRegistered(List<UUID> fileUuids) {
        this.fileUuids = List.copyOf(fileUuids);
        status = Status.PENDING_REVIEW_SUBMISSION;
    }

    public void reviewSubmitted(UUID approvalUuid) {
        this.approvalUuid = approvalUuid.toString();
        status = Status.PENDING_REVIEW;
    }

    public void fail(Status failure, String reasonCode) {
        this.status = failure;
        this.reasonCode = reasonCode;
    }

    public void decide(boolean approved) {
        status = approved ? Status.APPROVED : Status.REJECTED;
    }

    public enum Status {
        PENDING_DOCUMENT, PENDING_REVIEW_SUBMISSION, PENDING_REVIEW,
        DOCUMENT_FAILED, REVIEW_SUBMISSION_FAILED, APPROVED, REJECTED
    }
}
