package com.nirvana.auth.dto.password;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 비밀번호 재설정 인증번호 확인 요청 (AUTH-88). */
public record VerifyPasswordResetEmailRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Pattern(regexp = "[0-9]{6}", message = "인증번호는 숫자 6자리로 입력해주세요.") String code
) {
}
