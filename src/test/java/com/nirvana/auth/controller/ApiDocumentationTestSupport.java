package com.nirvana.auth.controller;

import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.documentationConfiguration;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.repository.AdminMemberQueryRepository;
import com.nirvana.auth.repository.SocialAccountRepository;
import com.nirvana.auth.repository.AdminRepository;
import com.nirvana.auth.service.AdminLoginService;
import com.nirvana.auth.service.AdminMemberRestrictionService;
import com.nirvana.auth.service.EmailChangeService;
import com.nirvana.auth.service.OperatorEmailChangeService;
import com.nirvana.auth.service.MarketingConsentService;
import com.nirvana.auth.service.LoginService;
import com.nirvana.auth.service.MemberProfileNames;
import com.nirvana.auth.service.OperatorAccountService;
import com.nirvana.auth.service.OperatorLoginService;
import com.nirvana.auth.service.OperatorSignupEmailVerificationService;
import com.nirvana.auth.service.OwnerSignupService;
import com.nirvana.auth.service.OwnerApplicationEventService;
import com.nirvana.auth.service.OwnerSignupEvents;
import com.nirvana.auth.service.OwnerReviewResultService;
import com.nirvana.auth.service.PasswordChangeService;
import com.nirvana.auth.service.PasswordResetService;
import com.nirvana.auth.service.SessionService;
import com.nirvana.auth.service.SignupEmailVerificationService;
import com.nirvana.auth.service.SignupService;
import com.nirvana.auth.service.StaffAccountService;
import com.nirvana.auth.service.UserAccountService;
import com.nirvana.auth.service.WithdrawalService;
import com.nirvana.auth.support.TestInternalTokens;
import com.nirvana.auth.support.TestJwtKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.MediaType;
import org.springframework.restdocs.RestDocumentationContextProvider;
import org.springframework.restdocs.RestDocumentationExtension;
import org.springframework.restdocs.templates.TemplateFormats;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * REST Docs 테스트 공통 설정. DB 없이 애플리케이션을 띄우고 DB에 닿는 서비스는 목으로 바꾼다.
 * 모든 문서 테스트가 같은 목 구성을 써서 Spring 컨텍스트를 한 번만 만든다.
 */
@ActiveProfiles("local")
@SpringBootTest(properties = {
    "auth.outbox.publishing-enabled=false",
    "spring.mail.username=sender@example.invalid",
    "spring.mail.password=unused-test-password",
    "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
            + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
            + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"
})
@ExtendWith(RestDocumentationExtension.class)
abstract class ApiDocumentationTestSupport {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    protected OwnerApplicationEventService ownerApplicationEvents;

    @MockitoBean
    protected OwnerSignupEvents ownerSignupEvents;

    @MockitoBean
    protected UserAccountService accounts;

    @MockitoBean
    protected SocialAccountRepository socialAccounts;

    @MockitoBean
    protected AdminMemberQueryRepository adminMembers;

    @MockitoBean
    protected MemberProfileNames memberProfileNames;

    @MockitoBean
    protected AdminMemberRestrictionService memberRestrictions;

    @MockitoBean
    protected MarketingConsentService marketingConsents;

    @MockitoBean
    protected SignupEmailVerificationService verification;

    @MockitoBean
    protected OperatorSignupEmailVerificationService operatorVerification;

    @MockitoBean
    protected LoginService login;

    @MockitoBean
    protected OperatorLoginService operatorLogin;

    @MockitoBean
    protected OwnerSignupService ownerSignup;

    @MockitoBean
    protected OwnerReviewResultService ownerReviewResults;

    @MockitoBean
    protected AdminLoginService adminLogin;

    @MockitoBean
    protected SessionService sessions;

    @MockitoBean
    protected PasswordChangeService passwords;

    @MockitoBean
    protected PasswordResetService passwordReset;

    @MockitoBean
    protected WithdrawalService withdrawals;

    @MockitoBean
    protected EmailChangeService emailChange;

    @MockitoBean
    protected OperatorEmailChangeService operatorEmailChange;

    @MockitoBean
    protected StaffAccountService staffAccounts;

    @MockitoBean
    protected OperatorAccountService operatorAccounts;

    @MockitoSpyBean
    protected SignupService signup;

    @MockitoBean
    protected AdminRepository admins;

    protected MockMvc mvc;

    @DynamicPropertySource
    static void jwtKeys(DynamicPropertyRegistry registry) {
        TestJwtKeys.register(registry);
        TestInternalTokens.register(registry);
    }

    @BeforeEach
    void setUpMockMvc(RestDocumentationContextProvider restDocumentation) {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("internalAuthFilter", FilterRegistrationBean.class).getFilter())
                .apply(documentationConfiguration(restDocumentation).snippets()
                        .withTemplateFormat(TemplateFormats.markdown()))
                .build();
    }

    protected ResultActions submit(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions expectError(ResultActions response, int statusCode, String code) throws Exception {
        return response.andExpect(status().is(statusCode))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value(code))
                .andExpect(jsonPath("$.error.traceId").isNotEmpty());
    }
}
