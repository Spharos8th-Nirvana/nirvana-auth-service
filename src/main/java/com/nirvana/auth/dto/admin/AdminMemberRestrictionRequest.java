package com.nirvana.auth.dto.admin;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminMemberRestrictionRequest(@NotNull Action action, @Size(max = 255) String reason,
                                            @Size(max = 1000) String memo) {
    public AdminMemberRestrictionRequest {
        reason = normalize(reason);
        memo = normalize(memo);
    }

    @AssertTrue(message = "이용 제한 사유를 입력해주세요.")
    public boolean isReasonProvidedForSuspension() {
        return action != Action.SUSPEND || reason != null;
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public enum Action {
        SUSPEND, RELEASE
    }
}
