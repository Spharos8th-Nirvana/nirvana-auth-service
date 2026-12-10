package com.nirvana.auth.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    // 공통 코드: 다른 서비스와 같은 이름·의미를 쓴다 (명세 에러 코드 시트 A)
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력값을 확인해주세요."),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식을 확인해주세요."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 주소를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "허용하지 않는 요청 방식입니다."),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "일시적으로 요청을 처리할 수 없습니다. 잠시 후 다시 시도해주세요."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),

    // Auth 업무 코드 (명세 에러 코드 시트 B)
    EMAIL_ALREADY_USED(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),
    INVALID_EMAIL_VERIFICATION_CODE(HttpStatus.BAD_REQUEST, "인증번호가 일치하지 않거나 만료되었습니다."),
    INVALID_EMAIL_VERIFICATION_TOKEN(HttpStatus.BAD_REQUEST, "이메일 인증을 다시 진행해주세요."),
    EMAIL_RESEND_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "잠시 후 인증번호를 다시 요청해주세요."),
    EMAIL_DELIVERY_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "인증 메일을 보내지 못했습니다. 잠시 후 다시 요청해주세요."),
    SOCIAL_AUTH_FAILED(HttpStatus.BAD_REQUEST, "소셜 인증을 완료하지 못했습니다."),
    INVALID_SOCIAL_SIGNUP_TOKEN(HttpStatus.BAD_REQUEST, "소셜 가입 정보가 만료되었거나 이미 사용되었습니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    ACCOUNT_SUSPENDED(HttpStatus.FORBIDDEN, "이용이 제한된 계정입니다."),
    MEMBER_RESTRICTION_STATUS_CONFLICT(HttpStatus.CONFLICT, "현재 계정 상태에서는 이용 제한을 변경할 수 없습니다."),
    INVALID_ACCOUNT_STATUS(HttpStatus.CONFLICT, "현재 계정 상태에서는 탈퇴를 신청하거나 취소할 수 없습니다."),
    ACCOUNT_PENDING_APPROVAL(HttpStatus.FORBIDDEN, "가입 심사가 진행 중인 계정입니다. 승인 후 로그인할 수 있습니다."),
    LOGIN_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "로그인 시도가 많습니다. 5분 후 다시 시도해주세요."),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않습니다."),
    OPERATOR_NOT_FOUND(HttpStatus.NOT_FOUND, "운영자 계정을 찾을 수 없습니다."),

    // 서비스 간 호출 코드 (명세 에러 코드 시트 내부). Gateway 우회나 키 설정 오류에서만 난다.
    INVALID_INTERNAL_TOKEN(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    IDEMPOTENCY_CONFLICT(HttpStatus.CONFLICT, "같은 요청 키에 다른 내용이 사용되었습니다.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return name();
    }

    public String message() {
        return message;
    }
}
