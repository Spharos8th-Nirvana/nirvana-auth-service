package com.nirvana.auth.dto.signup;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record OwnerSignupDocument(
        @NotBlank @Pattern(regexp = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
        String mediaUuid,
        @NotBlank @Size(max = 50) String storageKey,
        @NotBlank @Size(max = 255) String originalFileName,
        @NotBlank @Pattern(regexp = "application/pdf|image/jpeg|image/png") String mimeType,
        @NotNull @Positive @Max(10L * 1024 * 1024) Long fileSize
) {
    public static final int MAX_COUNT = 5;

    @JsonIgnore
    @AssertTrue(message = "저장 경로는 파일 UUID와 MIME 유형에 일치해야 합니다.")
    public boolean isStorageKeyValid() {
        if (mediaUuid == null || storageKey == null || mimeType == null) {
            return true;
        }
        String extension = switch (mimeType) {
            case "application/pdf" -> "pdf";
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> null;
        };
        return extension != null && storageKey.equals("documents/" + mediaUuid + "." + extension);
    }
}
