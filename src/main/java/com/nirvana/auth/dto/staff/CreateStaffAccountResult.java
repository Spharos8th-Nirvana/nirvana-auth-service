package com.nirvana.auth.dto.staff;

import com.nirvana.auth.domain.OperatorAccount;

public record CreateStaffAccountResult(String operatorUuid, OperatorAccount.Status status) {
}
