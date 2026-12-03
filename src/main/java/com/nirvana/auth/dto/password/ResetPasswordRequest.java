package com.nirvana.auth.dto.password;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.nirvana.auth.dto.PasswordPolicy;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 비밀번호 재설정 요청 (AUTH-88). 새 비밀번호는 가입과 같은 정책(AUTH-15)을 따른다. */
public record ResetPasswordRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotNull UUID resetToken,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank String newPassword,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank String newPasswordConfirmation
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

    @JsonIgnore
    @AssertTrue(message = "새 비밀번호와 비밀번호 확인이 일치하지 않습니다.")
    public boolean isNewPasswordConfirmed() {
        return newPassword == null || newPasswordConfirmation == null || newPassword.equals(newPasswordConfirmation);
    }

    @Override
    public String toString() {
        return "ResetPasswordRequest";
    }
}
