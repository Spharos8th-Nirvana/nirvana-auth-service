package com.nirvana.auth.config;

import com.nirvana.internalauth.PublicAccess;
import com.nirvana.internalauth.RequireAccountType;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;

@Configuration(proxyBeanMethods = false)
class AuthOpenApiConfiguration {

    private static final String ACCESS_TOKEN = "accessToken";

    @Bean
    OpenAPI authOpenApi() {
        return new OpenAPI()
                .info(new Info().title("NIRVANA Auth API").description("""
                        보호 API를 테스트할 때는 Gateway의 Swagger에서 Authorize를 열고 로그인 응답의 accessToken을 입력합니다.
                        USER는 일반 회원, OPERATOR는 사찰 운영자 계정입니다. 직원 비밀번호 초기화에는 같은 사찰의 OWNER 권한이 필요합니다.
                        공개 API는 Access Token 없이 호출할 수 있습니다. 탈퇴 대기 등 계정 상태에 따라 Gateway가 보호 API 접근을 제한할 수 있습니다.
                        /internal 경로는 서비스 간 호출용이며 Gateway를 통한 외부 테스트 대상에서 제외됩니다.
                        """))
                .components(new Components().addSecuritySchemes(ACCESS_TOKEN, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Gateway 테스트용 Access Token. 로그인 응답의 accessToken 값만 입력하세요.")));
    }

    @Bean
    OperationCustomizer documentAccessRequirements() {
        return (operation, handler) -> {
            String access;
            if (handler.hasMethodAnnotation(PublicAccess.class)
                    || AnnotatedElementUtils.hasAnnotation(handler.getBeanType(), PublicAccess.class)) {
                access = "공개 · Access Token 없이 호출";
            } else {
                RequireAccountType requirement = handler.getMethodAnnotation(RequireAccountType.class);
                if (requirement == null) {
                    requirement = AnnotatedElementUtils.findMergedAnnotation(
                            handler.getBeanType(), RequireAccountType.class);
                }
                if (requirement == null) {
                    return operation;
                }
                String accountTypes = Arrays.stream(requirement.value()).map(Enum::name)
                        .collect(Collectors.joining(" / "));
                access = accountTypes + " · Gateway에 Bearer Access Token 필요";
                operation.addSecurityItem(new SecurityRequirement().addList(ACCESS_TOKEN));
            }
            String description = operation.getDescription();
            operation.setDescription("**접근 권한** · " + access
                    + (description == null || description.isBlank() ? "" : "\n\n" + description));
            return operation;
        };
    }
}
