package com.nirvana.auth.exception;

import com.nirvana.internalauth.InternalAuthException;

import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.ChangePasswordRequest;
import com.nirvana.auth.dto.signup.SignupRequest;
import com.nirvana.auth.dto.social.SocialSignupRequest;
import com.nirvana.auth.dto.signup.OwnerSignupRequest;
import com.nirvana.auth.dto.operator.ChangeOperatorNameRequest;
import com.nirvana.auth.dto.staff.CreateStaffAccountRequest;
import com.nirvana.auth.dto.staff.ResetStaffPasswordRequest;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(InternalAuthException.class)
    ResponseEntity<ApiResponse<Void>> handleInternalAuthException(InternalAuthException exception) {
        ErrorCode code = switch (exception.reason()) {
            case INVALID_INTERNAL_TOKEN -> ErrorCode.INVALID_INTERNAL_TOKEN;
            case UNAUTHORIZED -> ErrorCode.UNAUTHORIZED;
            case FORBIDDEN -> ErrorCode.FORBIDDEN;
        };
        return ResponseEntity.status(code.status()).body(body(code, traceId()));
    }

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        String traceId = traceId();
        if (errorCode.status().is5xxServerError()) {
            log.warn("Auth request failed. code={} traceId={}", errorCode.code(), traceId, exception);
        }
        return ResponseEntity.status(errorCode.status()).body(body(errorCode, traceId));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Object target = exception.getBindingResult().getTarget();
        var details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiResponse.FieldViolation(inputField(target, error.getField()),
                        error.getDefaultMessage()))
                .toList();
        var errorCode = ErrorCode.VALIDATION_FAILED;
        var body = new ApiResponse<Void>(false, null,
                new ApiResponse.ApiError(errorCode.code(), errorCode.message(), traceId(), details));
        return handleExceptionInternal(exception, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(exception, body(ErrorCode.INVALID_REQUEST, traceId()), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // 프레임워크 기본 본문(없음 또는 ProblemDetail, 예: 경로 변수 타입 오류)을 공통 오류 형식으로 바꾼다.
        if (body == null || body instanceof ProblemDetail) {
            String traceId = traceId();
            if (status.is5xxServerError()) {
                log.error("Auth request failed. traceId={}", traceId, exception);
            }
            body = body(forStatus(status), traceId);
        }
        return super.handleExceptionInternal(exception, body, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception exception) {
        String traceId = traceId();
        if (exception instanceof ErrorResponse error && !error.getStatusCode().is5xxServerError()) {
            return ResponseEntity.status(error.getStatusCode()).headers(error.getHeaders())
                    .body(body(forStatus(error.getStatusCode()), traceId));
        }

        log.error("Auth request failed. traceId={}", traceId, exception);
        ErrorCode errorCode = ErrorCode.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(errorCode.status()).body(body(errorCode, traceId));
    }

    private static ApiResponse<Void> body(ErrorCode errorCode, String traceId) {
        return new ApiResponse<>(false, null, new ApiResponse.ApiError(errorCode.code(), errorCode.message(), traceId));
    }

    // 프레임워크가 정한 HTTP 상태는 유지하고 본문 코드만 공통 코드로 맞춘다.
    // 위 표에 없는 4xx(406·413·415 등)는 INVALID_REQUEST, 그 외 5xx는 INTERNAL_SERVER_ERROR.
    private static ErrorCode forStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> ErrorCode.UNAUTHORIZED;
            case 403 -> ErrorCode.FORBIDDEN;
            case 404 -> ErrorCode.NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 503 -> ErrorCode.SERVICE_UNAVAILABLE;
            default -> status.is4xxClientError() ? ErrorCode.INVALID_REQUEST : ErrorCode.INTERNAL_SERVER_ERROR;
        };
    }

    /** @AssertTrue 메서드 검증의 필드 이름(예: newPasswordLengthValid)을 요청 JSON 필드 이름으로 바꾼다. */
    private static String inputField(Object target, String field) {
        if (target instanceof SignupRequest || target instanceof SocialSignupRequest || target instanceof OwnerSignupRequest
                || target instanceof CreateStaffAccountRequest || target instanceof ChangeOperatorNameRequest) {
            return signupInputField(field);
        }
        if (target instanceof ChangePasswordRequest || target instanceof ResetStaffPasswordRequest) {
            return changePasswordInputField(field);
        }
        return field;
    }

    private static String changePasswordInputField(String field) {
        return switch (field) {
            case "newPasswordLengthValid", "newPasswordCompositionValid", "newPasswordWithinBcryptLimit" ->
                    "newPassword";
            case "newPasswordConfirmed" -> "newPasswordConfirmation";
            default -> field;
        };
    }

    private static String signupInputField(String field) {
        return switch (field) {
            case "passwordLengthValid", "passwordCompositionValid", "passwordWithinBcryptLimit" -> "password";
            case "passwordConfirmed" -> "passwordConfirmation";
            case "nameValid" -> "name";
            case "countryCodeValid" -> "countryCode";
            default -> field;
        };
    }

    private static String traceId() {
        String traceId = MDC.get("traceId");
        return traceId == null ? UUID.randomUUID().toString() : traceId;
    }
}
