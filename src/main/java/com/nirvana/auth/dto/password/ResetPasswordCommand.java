package com.nirvana.auth.dto.password;

import java.util.UUID;

/** 비밀번호 재설정 입력 (AUTH-88). */
public record ResetPasswordCommand(String email, UUID resetToken, String newPassword) {

    @Override
    public String toString() {
        return "ResetPasswordCommand[email=" + email + "]";
    }
}
