package com.nirvana.auth.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.dto.admin.AdminMemberRestrictionRequest.Action;
import com.nirvana.auth.support.TestInternalTokens;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AdminMemberRestrictionApiDocumentationTest extends ApiDocumentationTestSupport {

    private static final UUID MEMBER = UUID.fromString("8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b");
    private static final UUID ADMIN = UUID.fromString("5d6acd75-b9bd-4dbc-850a-247fc5c0b549");
    private static final String PATH = "/api/v1/admin/members/" + MEMBER + "/restriction";

    @Test
    void adminCanSuspendMember() throws Exception {
        when(memberRestrictions.changeRestriction(MEMBER, Action.SUSPEND)).thenReturn(Status.SUSPENDED);

        mvc.perform(change("ADMIN", """
                {"action":"SUSPEND"}
                """)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"))
                .andDo(document("admin/members/restriction/succeeded"));
    }

    @Test
    void requiresAction() throws Exception {
        expectError(mvc.perform(change("ADMIN", """
                {}
                """)), 400, "VALIDATION_FAILED");
        verifyNoInteractions(memberRestrictions);
    }

    @Test
    void rejectsRegularMember() throws Exception {
        expectError(mvc.perform(change("USER", """
                {"action":"RELEASE"}
                """)), 403, "FORBIDDEN");
        verifyNoInteractions(memberRestrictions);
    }

    private MockHttpServletRequestBuilder change(String accountType, String body) {
        return patch(PATH).contentType(MediaType.APPLICATION_JSON).content(body)
                .header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", ADMIN.toString()).header("X-Account-Type", accountType);
    }
}
