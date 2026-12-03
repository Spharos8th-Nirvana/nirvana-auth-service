package com.nirvana.auth.dto.password;

import java.util.UUID;

/** 재설정 증빙. 발급 후 30분 동안 한 번만 쓸 수 있다 (AUTH-88). */
public record VerifyPasswordResetEmailResponse(UUID resetToken) {
}
