package com.nirvana.auth.common.web;

import java.text.ParseException;
import java.util.List;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nirvana.auth.domain.AccountType;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.token.InternalTokenVerifier;

import lombok.RequiredArgsConstructor;

/**
 * Gateway가 넘긴 X-Internal-Token을 검증하고, 서명된 sub·accountType이 X-User-Id·X-Account-Type과 같을 때만
 * 사용자로 인정한다 (AUTH-36). 일반 회원(USER)이 아니면 403 FORBIDDEN.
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
        JWTClaimsSet claims = verifier.verify(request.getHeader(INTERNAL_TOKEN), List.of(InternalTokenVerifier.GATEWAY));
        String subject = claims.getSubject();
        String accountType;
        try {
            accountType = claims.getStringClaim("accountType");
        } catch (ParseException exception) {
            throw new BusinessException(ErrorCode.INVALID_INTERNAL_TOKEN);
        }
        if (subject == null || accountType == null
                || !subject.equals(request.getHeader(USER_ID))
                || !accountType.equals(request.getHeader(ACCOUNT_TYPE))) {
            throw new BusinessException(ErrorCode.INVALID_INTERNAL_TOKEN);
        }
        if (!AccountType.USER.name().equals(accountType)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return new AuthenticatedUser(subject);
    }
}
