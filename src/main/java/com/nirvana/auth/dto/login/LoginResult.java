package com.nirvana.auth.dto.login;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.dto.token.TokenPair;

public record LoginResult(TokenPair tokens, String accountUuid, AccountType accountType, String status) {
}
