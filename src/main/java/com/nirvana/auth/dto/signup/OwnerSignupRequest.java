package com.nirvana.auth.dto.signup;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.nirvana.auth.dto.NamePolicy;
import com.nirvana.auth.dto.PasswordPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record OwnerSignupRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
        @NotBlank @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String passwordConfirmation,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotNull UUID verificationToken,
        @NotBlank @Size(max = 100) String name,
        @NotNull(message = "필수 약관 동의 여부를 입력해주세요.")
        @AssertTrue(message = "필수 약관에 동의해야 가입할 수 있습니다.")
        Boolean requiredTermsAgreed,
        @NotNull RegistrationType registrationType,
        @NotBlank @Pattern(regexp = "\\d{10}", message = "등록번호는 하이픈 없이 숫자 10자리로 입력해주세요.")
        String registrationNumber,
        @NotBlank @Size(max = 150) String businessName,
        @NotBlank @Size(max = 100) String representativeName,
        @NotNull @PastOrPresent LocalDate openingDate,
        @NotNull @Size(min = 1, max = OwnerSignupDocument.MAX_COUNT)
        List<@NotNull @Valid OwnerSignupDocument> documents
) {
    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.LENGTH_MESSAGE)
    public boolean isPasswordLengthValid() {
        return PasswordPolicy.hasValidLength(password);
    }

    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.COMPOSITION_MESSAGE)
    public boolean isPasswordCompositionValid() {
        return PasswordPolicy.hasValidComposition(password);
    }

    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.BCRYPT_LIMIT_MESSAGE)
    public boolean isPasswordWithinBcryptLimit() {
        return PasswordPolicy.isWithinBcryptLimit(password);
    }

    @JsonIgnore
    @AssertTrue(message = NamePolicy.COMMON_MESSAGE)
    public boolean isNameValid() {
        return NamePolicy.matchesCommonRule(name);
    }

    @JsonIgnore
    @AssertTrue(message = "비밀번호와 비밀번호 확인이 일치하지 않습니다.")
    public boolean isPasswordConfirmed() {
        return password == null || passwordConfirmation == null || password.equals(passwordConfirmation);
    }

    @JsonIgnore
    @AssertTrue(message = "증빙 파일 UUID는 신청 내에서 중복될 수 없습니다.")
    public boolean isDocumentListUnique() {
        return documents == null || documents.stream().filter(java.util.Objects::nonNull)
                .map(OwnerSignupDocument::mediaUuid).distinct().count() == documents.size();
    }

    @Override
    public String toString() {
        return "OwnerSignupRequest";
    }

    public enum RegistrationType {
        BUSINESS, UNIQUE_NUMBER
    }
}
