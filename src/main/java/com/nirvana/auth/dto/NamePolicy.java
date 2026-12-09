package com.nirvana.auth.dto;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 이름 입력 규칙 (AUTH-96). 일반 가입과 운영자 가입이 함께 쓴다. 비어 있는 값은 @NotBlank가 따로 막으므로 통과시킨다.
 */
public final class NamePolicy {
    public static final String COMMON_MESSAGE = "이름에는 숫자와 이모지를 쓸 수 없습니다.";

    private static final Pattern INTERNATIONAL_NAME =
            Pattern.compile("[\\p{L}\\p{M}'’.-]+(?: +[\\p{L}\\p{M}'’.-]+)*");

    private static final Set<String> COUNTRY_CODES = Set.of(Locale.getISOCountries());
    private static final Pattern HANGUL = Pattern.compile("\\p{IsHangul}");

    public static boolean isSupportedCountry(String countryCode) {
        return countryCode == null || COUNTRY_CODES.contains(countryCode.toUpperCase(Locale.ROOT));
    }

    public static boolean matchesCountryRule(String name, String countryCode) {
        if (name == null || name.isBlank()) {
            return true;
        }
        if ("KR".equalsIgnoreCase(countryCode)) {
            return name.matches("[가-힣]+");
        }
        return matchesCommonRule(name) && (countryCode == null || !HANGUL.matcher(name).find());
    }

    private NamePolicy() {
    }

    /** 국가를 고르지 않았을 때의 공통 규칙. 문자·결합 부호, 이름 내부 공백, 지정 기호(- ' ’ .)만 허용한다. */
    public static boolean matchesCommonRule(String name) {
        if (name == null || name.isBlank()) {
            return true;
        }
        return INTERNATIONAL_NAME.matcher(name).matches() && name.codePoints().anyMatch(Character::isLetter);
    }
}
