package com.nirvana.auth.dto.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ChangeEmailRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotNull UUID verificationToken
) {
}
