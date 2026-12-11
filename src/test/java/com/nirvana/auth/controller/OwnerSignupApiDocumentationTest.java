package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.OwnerApplication;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.OwnerSignupService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OwnerSignupApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String PATH = "/api/v1/auth/operators/signup";
    private static final String BODY = """
            {"email":"owner@example.invalid","password":"Example123","passwordConfirmation":"Example123",
             "verificationToken":"5d6acd75-b9bd-4dbc-850a-247fc5c0b549","name":"김담당","requiredTermsAgreed":true,
             "registrationType":"UNIQUE_NUMBER","registrationNumber":"1234567890","businessName":"사찰",
             "representativeName":"대표자","openingDate":"2020-01-01",
             "documents":[{"mediaUuid":"e0915919-e154-47ca-ad45-533d6ac7310e",
                "storageKey":"documents/e0915919-e154-47ca-ad45-533d6ac7310e.pdf",
                "originalFileName":"사업자등록증.pdf","mimeType":"application/pdf","fileSize":123456}]}
            """;

    @Test
    void returnsPendingReview() throws Exception {
        UUID reviewUuid = UUID.randomUUID();
        String operatorUuid = UUID.randomUUID().toString();
        when(ownerSignup.signup(any())).thenReturn(new OwnerSignupService.Result(
                operatorUuid, reviewUuid, UUID.randomUUID(), OwnerApplication.Status.PENDING_DOCUMENT));

        submit(PATH, BODY).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.operatorUuid").value(operatorUuid))
                .andExpect(jsonPath("$.data.applicationUuid").value(reviewUuid.toString()))
                .andExpect(jsonPath("$.data.status").value("PENDING_DOCUMENT"))
                .andDo(document("auth/owner-signup/accepted"));
    }

    @Test
    void returnsProgressForTheStatusToken() throws Exception {
        UUID applicationUuid = UUID.randomUUID();
        UUID statusToken = UUID.randomUUID();
        when(ownerSignup.progress(applicationUuid, statusToken)).thenReturn(
                new OwnerSignupService.Progress(OwnerApplication.Status.DOCUMENT_FAILED, "INVALID_DOCUMENT"));

        mvc.perform(get(PATH + "/{applicationUuid}", applicationUuid)
                        .header("X-Signup-Status-Token", statusToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.data.status").value("DOCUMENT_FAILED"))
                .andExpect(jsonPath("$.data.reasonCode").value("INVALID_DOCUMENT"));
    }

    @Test
    void requiresEvidence() throws Exception {
        submit(PATH, BODY.replaceFirst("(?s)\"documents\":\\[.*?\\]", "\"documents\":[]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("documents"));
        verifyNoInteractions(ownerSignup);
    }

    @Test
    void rejectsStorageKeyWithAnExtensionThatDoesNotMatchMimeType() throws Exception {
        submit(PATH, BODY.replace("6ac7310e.pdf", "6ac7310e.png"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(ownerSignup);
    }

    @Test
    void requiresTermsAgreement() throws Exception {
        submit(PATH, BODY.replace("\"requiredTermsAgreed\":true", "\"requiredTermsAgreed\":false"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("requiredTermsAgreed"))
                .andExpect(jsonPath("$.error.details[0].reason").value("필수 약관에 동의해야 가입할 수 있습니다."))
                .andDo(document("auth/owner-signup/terms-required"));
        verifyNoInteractions(ownerSignup);
    }

    @Test
    void rejectsNameWithDigits() throws Exception {
        submit(PATH, BODY.replace("\"name\":\"김담당\"", "\"name\":\"담당1\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("name"))
                .andExpect(jsonPath("$.error.details[0].reason").value("이름에는 숫자와 이모지를 쓸 수 없습니다."));
        verifyNoInteractions(ownerSignup);
    }

    @ParameterizedTest
    @ValueSource(strings = {"123-45-67890", "123456789", "12345678901", "12345abcde"})
    void rejectsRegistrationNumberNotTenDigits(String registrationNumber) throws Exception {
        submit(PATH, BODY.replace("\"registrationNumber\":\"1234567890\"",
                        "\"registrationNumber\":\"" + registrationNumber + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("registrationNumber"))
                .andExpect(jsonPath("$.error.details[0].reason").value("등록번호는 하이픈 없이 숫자 10자리로 입력해주세요."));
        verifyNoInteractions(ownerSignup);
    }

    @Test
    void documentsTokenFromAnotherAccountType() throws Exception {
        when(ownerSignup.signup(any())).thenThrow(new BusinessException(ErrorCode.INVALID_EMAIL_VERIFICATION_TOKEN));

        submit(PATH, BODY).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_EMAIL_VERIFICATION_TOKEN"))
                .andDo(document("auth/owner-signup/invalid-verification-token"));
    }

    @Test
    void rejectsMismatchedPasswordAtController() throws Exception {
        submit(PATH, BODY.replace("\"passwordConfirmation\":\"Example123\"", "\"passwordConfirmation\":\"Another123\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details[0].field").value("passwordConfirmation"));
        verifyNoInteractions(ownerSignup);
    }
}
