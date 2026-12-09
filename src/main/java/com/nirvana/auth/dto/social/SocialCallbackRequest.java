package com.nirvana.auth.dto.social;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record SocialCallbackRequest(@NotBlank @Size(max = 4096) String code, @NotNull UUID state,
        @NotBlank @Pattern(regexp = "[a-f0-9]{64}") String browserVerifier) {

    @Override
    public String toString() {
        return "SocialCallbackRequest";
    }
}
