package com.nirvana.auth.dto.staff;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.nirvana.auth.dto.NamePolicy;
import com.nirvana.auth.dto.PasswordPolicy;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 직원 계정 생성 요청 (AUTH-65·66). 초기 비밀번호는 가입과 같은 정책(AUTH-15), 이름은 AUTH-96 공통 규칙을 따른다. */
public record CreateStaffAccountRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
        @NotBlank @Size(max = 100) String name
) {
    @JsonIgnore
    @AssertTrue(message = NamePolicy.COMMON_MESSAGE)
    public boolean isNameValid() {
        return NamePolicy.matchesCommonRule(name);
    }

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

    @Override
    public String toString() {
        return "CreateStaffAccountRequest";
    }
}
