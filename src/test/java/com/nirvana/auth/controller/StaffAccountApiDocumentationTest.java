package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.staff.CreateStaffAccountCommand;
import com.nirvana.auth.dto.staff.CreateStaffAccountResult;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.support.TestInternalTokens;
import com.nirvana.internalauth.InternalAuthFilter;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class StaffAccountApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String PATH = "/internal/operators/staff";
    private static final String STAFF = "8e1f2d3c-4b5a-4c6d-9e8f-0a1b2c3d4e5f";
    private static final String KEY = "temple-staff-request-1";
    private static final String VALID = """
            {"email":"staff@example.invalid","password":"Example123!","name":"김직원"}""";
    private static final CreateStaffAccountCommand COMMAND =
            new CreateStaffAccountCommand(KEY, "staff@example.invalid", "Example123!", "김직원");

    @Test
    void documentsCreate() throws Exception {
        when(staffAccounts.create(COMMAND))
                .thenReturn(new CreateStaffAccountResult(STAFF, OperatorAccount.Status.ACTIVE));

        create(VALID, KEY).andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.operatorUuid").value(STAFF))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andDo(document("internal/operators/staff/created"));
    }

    @Test
    void rejectsMissingOrInvalidName() throws Exception {
        expectError(create(VALID.replace(",\"name\":\"김직원\"", ""), KEY), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("name"))
                .andDo(document("internal/operators/staff/name-required"));
        expectError(create(VALID.replace("김직원", "직원1"), KEY), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("name"))
                .andExpect(jsonPath("$.error.details[0].reason").value("이름에는 숫자와 이모지를 쓸 수 없습니다."));
        verifyNoInteractions(staffAccounts);
    }

    @Test
    void documentsEmailAlreadyUsed() throws Exception {
        when(staffAccounts.create(COMMAND)).thenThrow(new BusinessException(ErrorCode.EMAIL_ALREADY_USED));

        expectError(create(VALID, KEY), 409, "EMAIL_ALREADY_USED")
                .andDo(document("internal/operators/staff/email-already-used"));
    }

    @Test
    void documentsIdempotencyConflict() throws Exception {
        when(staffAccounts.create(COMMAND)).thenThrow(new BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT));

        expectError(create(VALID, KEY), 409, "IDEMPOTENCY_CONFLICT")
                .andDo(document("internal/operators/staff/idempotency-conflict"));
    }

    @Test
    void documentsPolicyViolation() throws Exception {
        expectError(create("""
                {"email":"not-an-email","password":"short"}""", KEY), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[*].field", Matchers.hasItems("email", "password")))
                .andDo(document("internal/operators/staff/validation-failed"));
        verify(staffAccounts, never()).create(any());
    }

    @Test
    void rejectsMissingIdempotencyKey() throws Exception {
        expectError(create(VALID, null), 400, "INVALID_REQUEST");
        verify(staffAccounts, never()).create(any());
    }

    @Test
    void documentsDelete() throws Exception {
        deleteStaff(STAFF).andExpect(status().isNoContent())
                .andDo(document("internal/operators/staff/deleted"));

        verify(staffAccounts).delete(STAFF);
    }

    @Test
    void documentsDeleteOfMissingAccount() throws Exception {
        doThrow(new BusinessException(ErrorCode.OPERATOR_NOT_FOUND)).when(staffAccounts).delete(STAFF);

        expectError(deleteStaff(STAFF), 404, "OPERATOR_NOT_FOUND")
                .andDo(document("internal/operators/staff/operator-not-found"));
    }

    @Test
    void rejectsMalformedOperatorUuid() throws Exception {
        expectError(deleteStaff("not-a-uuid"), 400, "INVALID_REQUEST");
        verify(staffAccounts, never()).delete(any());
    }

    // 결정 34: 서비스 간 호출은 헤더 없이 온다
    @Test
    void acceptsServiceCallWithoutInternalToken() throws Exception {
        mvc.perform(delete(PATH + "/" + STAFF)).andExpect(status().isNoContent());
        verify(staffAccounts).delete(STAFF);
    }

    // 헤더를 붙였다면 Gateway 요청과 같이 검증한다
    @Test
    void rejectsWrongInternalToken() throws Exception {
        expectError(mvc.perform(delete(PATH + "/" + STAFF)
                .header(InternalAuthFilter.INTERNAL_TOKEN, "wrong-" + TestInternalTokens.SECRET)),
                401, "INVALID_INTERNAL_TOKEN");
        verify(staffAccounts, never()).delete(any());
    }

    private ResultActions deleteStaff(String staffUuid) throws Exception {
        return mvc.perform(delete(PATH + "/" + staffUuid)
                .header(InternalAuthFilter.INTERNAL_TOKEN, TestInternalTokens.SECRET));
    }

    private ResultActions create(String body, String idempotencyKey) throws Exception {
        var request = post(PATH).contentType(MediaType.APPLICATION_JSON).content(body)
                .header(InternalAuthFilter.INTERNAL_TOKEN, TestInternalTokens.SECRET);
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(request);
    }
}
