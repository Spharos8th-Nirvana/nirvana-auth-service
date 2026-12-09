package com.nirvana.auth.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.service.WithdrawalService.Requested;
import com.nirvana.auth.support.TestInternalTokens;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class WithdrawalApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String PATH = "/api/v1/auth/me/withdrawal";
    private static final String USER = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549";

    @Test
    void requestsWithdrawalWithSevenDayGracePeriod() throws Exception {
        when(withdrawals.request(USER)).thenReturn(new Requested(Status.WITHDRAWN_PENDING,
                Instant.parse("2026-12-03T08:00:00Z"), Instant.parse("2026-12-10T08:00:00Z")));

        mvc.perform(asUser(post(PATH)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.status").value("WITHDRAWN_PENDING"))
                .andExpect(jsonPath("$.data.withdrawalRequestedAt").value("2026-12-03T08:00:00Z"))
                .andExpect(jsonPath("$.data.gracePeriodEndsAt").value("2026-12-10T08:00:00Z"))
                .andDo(document("auth/me/withdrawal/requested"));
    }

    @Test
    void cancelsWithdrawal() throws Exception {
        when(withdrawals.cancel(USER)).thenReturn(Status.ACTIVE);

        mvc.perform(asUser(delete(PATH)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andDo(document("auth/me/withdrawal/cancelled"));
    }

    @Test
    void rejectsRequestWithoutGatewayAuthentication() throws Exception {
        expectError(mvc.perform(post(PATH)), 401, "UNAUTHORIZED");
        verifyNoInteractions(withdrawals);
    }

    @Test
    void documentsWithdrawalOperationsInOpenApi() throws Exception {
        String path = "$.paths['" + PATH + "']";
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path + ".post.summary").value("회원 탈퇴 신청"))
                .andExpect(jsonPath(path + ".post.responses['202']").exists())
                .andExpect(jsonPath(path + ".delete.summary").value("회원 탈퇴 신청 취소"))
                .andExpect(jsonPath(path + ".delete.responses['409']").exists());
    }

    private static MockHttpServletRequestBuilder asUser(MockHttpServletRequestBuilder request) {
        return request.header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", USER)
                .header("X-Account-Type", "USER");
    }
}
