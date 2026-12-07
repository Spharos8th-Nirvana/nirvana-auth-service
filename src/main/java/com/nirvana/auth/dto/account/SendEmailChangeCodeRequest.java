package com.nirvana.auth.dto.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendEmailChangeCodeRequest(
        @NotBlank @Email @Size(max = 255) String email
) {
}
