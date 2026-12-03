package com.nirvana.auth.dto;

import java.nio.charset.StandardCharsets;

/**
 * 비밀번호 정책 (AUTH-15). 가입·비밀번호 변경 요청이 함께 쓴다. 비어 있는 값은 @NotBlank가 따로 막으므로 통과시킨다.
 */
public final class PasswordPolicy {
    public static final String LENGTH_MESSAGE = "비밀번호는 8~64자여야 합니다.";
    public static final String COMPOSITION_MESSAGE =
            "비밀번호에 영문 대문자, 소문자, 숫자, 특수문자(!@#$%^&*) 중 3종류 이상을 포함해주세요.";
    public static final String BCRYPT_LIMIT_MESSAGE = "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.";

    private PasswordPolicy() {
    }

    /** 코드 포인트 기준 8~64자. */
    public static boolean hasValidLength(String password) {
        if (isBlank(password)) {
            return true;
        }
        int length = password.codePointCount(0, password.length());
        return length >= 8 && length <= 64;
    }

    /** 대문자·소문자·숫자·지정 특수문자 중 3종류 이상. 지정 외 문자는 허용하되 종류로 세지 않는다. */
    public static boolean hasValidComposition(String password) {
        if (isBlank(password)) {
            return true;
        }
        int categories = 0;
        categories += password.chars().anyMatch(c -> c >= 'A' && c <= 'Z') ? 1 : 0;
        categories += password.chars().anyMatch(c -> c >= 'a' && c <= 'z') ? 1 : 0;
        categories += password.chars().anyMatch(c -> c >= '0' && c <= '9') ? 1 : 0;
        categories += password.chars().anyMatch(c -> "!@#$%^&*".indexOf(c) >= 0) ? 1 : 0;
        return categories >= 3;
    }

    /** BCrypt 입력 제한. */
    public static boolean isWithinBcryptLimit(String password) {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    private static boolean isBlank(String password) {
        return password == null || password.isBlank();
    }
}
