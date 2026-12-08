package com.nirvana.auth.dto.signup.email;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record VerifySignupEmailRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Pattern(regexp = "[0-9]{6}", message = "인증번호는 숫자 6자리로 입력해주세요.") String code,
        @NotNull(message = "가입 유형을 입력해주세요.") SignupAccountType accountType
) {
}
