package com.nirvana.auth.dto.login;

public record LoginResponse(
        String accessToken,
        String refreshToken,
        long expiresIn,
        String accountUuid,
        String accountType,
        String status
) {

    public static LoginResponse from(LoginResult result) {
        return new LoginResponse(result.tokens().accessToken(), result.tokens().refreshToken(),
                result.tokens().expiresIn(), result.accountUuid(), result.accountType().name(), result.status());
    }

    @Override
    public String toString() {
        return "LoginResponse[accountUuid=" + accountUuid + ", accountType=" + accountType + ", status=" + status + "]";
    }
}
