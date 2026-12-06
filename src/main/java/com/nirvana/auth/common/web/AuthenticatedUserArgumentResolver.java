package com.nirvana.auth.common.web;

import java.util.UUID;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.token.InternalTokenVerifier;

import lombok.RequiredArgsConstructor;

/**
 * Gateway가 붙인 X-Internal-Token(공유 시크릿)을 확인한 뒤 X-User-Id·X-Account-Type을 사용자로 인정한다
 * (AUTH-36, 결정 34). 시크릿이 없거나 다르면 401 INVALID_INTERNAL_TOKEN, 신원 헤더가 없거나 형식이 틀리면
 * 401 UNAUTHORIZED, 인자 타입이 요구하는 계정 유형이 아니면 403 FORBIDDEN.
 * {@link AuthenticatedUser}는 일반 회원(USER), {@link AuthenticatedOperator}는 사찰 운영자(OPERATOR)만 받는다.
 */
@Component
@RequiredArgsConstructor
public class AuthenticatedUserArgumentResolver implements HandlerMethodArgumentResolver {

    public static final String INTERNAL_TOKEN = "X-Internal-Token";
    public static final String USER_ID = "X-User-Id";
    public static final String ACCOUNT_TYPE = "X-Account-Type";
    /** JWT sid. 현재 브라우저 세션이 필요한 API(비밀번호 변경)만 쓰므로 없어도 인증은 통과시킨다. */
    public static final String SESSION_ID = "X-Session-Id";

    private final InternalTokenVerifier verifier;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        Class<?> type = parameter.getParameterType();
        return AuthenticatedUser.class.equals(type) || AuthenticatedOperator.class.equals(type);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest request, WebDataBinderFactory binderFactory) {
        verifier.verify(request.getHeader(INTERNAL_TOKEN));
        String userId = request.getHeader(USER_ID);
        String accountType = request.getHeader(ACCOUNT_TYPE);
        if (!isUuid(userId) || accountType == null || accountType.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        boolean operator = AuthenticatedOperator.class.equals(parameter.getParameterType());
        AccountType required = operator ? AccountType.OPERATOR : AccountType.USER;
        if (!required.name().equals(accountType)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        String sessionId = request.getHeader(SESSION_ID);
        String sid = isUuid(sessionId) ? sessionId : null;
        return operator ? new AuthenticatedOperator(userId, sid) : new AuthenticatedUser(userId, sid);
    }

    private static boolean isUuid(String value) {
        if (value == null) {
            return false;
        }
        try {
            return UUID.fromString(value).toString().equals(value.toLowerCase());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
