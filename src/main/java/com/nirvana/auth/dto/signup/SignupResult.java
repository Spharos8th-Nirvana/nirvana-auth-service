package com.nirvana.auth.dto.signup;

import com.nirvana.auth.domain.UserAccount;

public record SignupResult(String userUuid, UserAccount.Status status) {
}
