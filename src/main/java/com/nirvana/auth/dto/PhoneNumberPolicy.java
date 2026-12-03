package com.nirvana.auth.dto;

/**
 * 휴대전화 번호 정책 (AUTH-95, 결정 36). 국내 휴대전화 번호만 받는다: 01X로 시작하는 숫자 10~11자리.
 * 하이픈·공백은 프론트가 빼고 보내며 서버는 제거하지 않고 거절한다. 형식만 검증하고 인증·중복 검사는 하지 않는다(AUTH-06).
 */
public final class PhoneNumberPolicy {
    /** {@code @Pattern}은 값 전체가 맞아야 하므로 앞뒤 고정 기호를 붙이지 않는다. */
    public static final String PATTERN = "01[016789][0-9]{7,8}";
    public static final String MESSAGE = "휴대전화 번호는 01X로 시작하는 숫자 10~11자리로 입력해주세요.";

    private PhoneNumberPolicy() {
    }
}
