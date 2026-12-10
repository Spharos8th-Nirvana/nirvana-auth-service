package com.nirvana.auth.dto.admin;

import jakarta.validation.constraints.NotNull;

public record AdminMemberRestrictionRequest(@NotNull Action action) {
    public enum Action {
        SUSPEND, RELEASE
    }
}
