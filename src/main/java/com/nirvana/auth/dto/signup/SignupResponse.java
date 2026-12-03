package com.nirvana.auth.dto.signup;

public record SignupResponse(String userUuid, String status) {

    public static SignupResponse from(SignupResult result) {
        return new SignupResponse(result.userUuid(), result.status().name());
    }
}
