package com.nirvana.auth.dto.account;

import com.nirvana.auth.domain.UserAccount;

/** 내 계정 정보 변경 입력. gender가 null이면 미입력으로 저장한다. */
public record UpdateMyAccountCommand(String phone, UserAccount.Gender gender) {
}
