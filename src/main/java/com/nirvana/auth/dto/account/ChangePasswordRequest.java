package com.nirvana.auth.dto.account;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nirvana.auth.dto.PasswordPolicy;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

/** 비밀번호 변경 요청 (AUTH-74). 새 비밀번호는 가입과 같은 정책(AUTH-15)을 따른다. */
public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @NotBlank String newPassword,
        @NotBlank String newPasswordConfirmation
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
        return "ChangePasswordRequest";
    }
}
