package com.nirvana.auth.dto.staff;

public record CreateStaffAccountResponse(String operatorUuid, String status) {
    public static CreateStaffAccountResponse from(CreateStaffAccountResult result) {
        return new CreateStaffAccountResponse(result.operatorUuid(), result.status().name());
    }
}
