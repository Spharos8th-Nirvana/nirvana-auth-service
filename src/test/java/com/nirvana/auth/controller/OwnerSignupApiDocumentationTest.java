package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.service.OwnerSignupService;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OwnerSignupApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String PATH = "/api/v1/auth/operators/signup";
    private static final String BODY = """
            {"email":"owner@example.invalid","password":"Example123","passwordConfirmation":"Example123",
             "registrationType":"UNIQUE_NUMBER","registrationNumber":"1234567890","businessName":"사찰",
             "representativeName":"대표자","openingDate":"2020-01-01",
             "certificateMediaUuid":"e0915919-e154-47ca-ad45-533d6ac7310e"}
            """;

    @Test
    void returnsPendingReview() throws Exception {
        UUID reviewUuid = UUID.randomUUID();
        String operatorUuid = UUID.randomUUID().toString();
        when(ownerSignup.signup(any())).thenReturn(new OwnerSignupService.Result(
                operatorUuid, reviewUuid, OperatorAccount.Status.PENDING_APPROVAL));

        submit(PATH, BODY).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.operatorUuid").value(operatorUuid))
                .andExpect(jsonPath("$.data.approvalRequestUuid").value(reviewUuid.toString()))
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"))
                .andDo(document("auth/owner-signup/accepted"));
    }

    @Test
    void requiresEvidence() throws Exception {
        submit(PATH, BODY.replace("\"certificateMediaUuid\":\"e0915919-e154-47ca-ad45-533d6ac7310e\"",
                        "\"certificateMediaUuid\":null"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("certificateMediaUuid"));
        verifyNoInteractions(ownerSignup);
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
