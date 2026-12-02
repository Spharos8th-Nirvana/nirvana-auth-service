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
 * 401 UNAUTHORIZED, 일반 회원(USER)이 아니면 403 FORBIDDEN.
 */
@Component
@RequiredArgsConstructor
public class AuthenticatedUserArgumentResolver implements HandlerMethodArgumentResolver {

    public static final String INTERNAL_TOKEN = "X-Internal-Token";
    public static final String USER_ID = "X-User-Id";
    public static final String ACCOUNT_TYPE = "X-Account-Type";

    private final InternalTokenVerifier verifier;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return AuthenticatedUser.class.equals(parameter.getParameterType());
    }

    @Override
    public AuthenticatedUser resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest request, WebDataBinderFactory binderFactory) {
        verifier.verify(request.getHeader(INTERNAL_TOKEN));
        String userId = request.getHeader(USER_ID);
        String accountType = request.getHeader(ACCOUNT_TYPE);
        if (!isUuid(userId) || accountType == null || accountType.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (!AccountType.USER.name().equals(accountType)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return new AuthenticatedUser(userId);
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
