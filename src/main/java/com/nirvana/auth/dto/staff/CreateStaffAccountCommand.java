package com.nirvana.auth.dto.staff;

/** @param idempotencyKey Member가 직원 추가 요청마다 정한 키. 재시도할 때 같은 값을 보낸다 */
public record CreateStaffAccountCommand(String idempotencyKey, String email, String password, String name) {
    @Override
    public String toString() {
        return "CreateStaffAccountCommand";
    }
}
