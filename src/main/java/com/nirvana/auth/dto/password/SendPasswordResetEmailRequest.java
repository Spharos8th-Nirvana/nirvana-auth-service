package com.nirvana.auth.dto.password;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 비밀번호 재설정 인증번호 발송 요청 (AUTH-88). */
public record SendPasswordResetEmailRequest(@NotBlank @Email @Size(max = 255) String email) {
}
