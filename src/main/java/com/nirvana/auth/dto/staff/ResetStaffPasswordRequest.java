package com.nirvana.auth.dto.staff;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.nirvana.auth.dto.PasswordPolicy;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

/** OWNER의 직원 비밀번호 초기화 요청 (AUTH-70). 새 비밀번호는 가입과 같은 정책(AUTH-15)을 따른다. */
public record ResetStaffPasswordRequest(
        @NotBlank @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String newPassword
) {
    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.LENGTH_MESSAGE)
    public boolean isNewPasswordLengthValid() {
        return PasswordPolicy.hasValidLength(newPassword);
    }

    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.COMPOSITION_MESSAGE)
    public boolean isNewPasswordCompositionValid() {
        return PasswordPolicy.hasValidComposition(newPassword);
    }

    @JsonIgnore
    @AssertTrue(message = PasswordPolicy.BCRYPT_LIMIT_MESSAGE)
    public boolean isNewPasswordWithinBcryptLimit() {
        return PasswordPolicy.isWithinBcryptLimit(newPassword);
    }

    @Override
    public String toString() {
        return "ResetStaffPasswordRequest";
    }
}
