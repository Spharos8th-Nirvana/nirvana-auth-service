package com.nirvana.auth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.Admin;
import com.nirvana.auth.support.TestInternalTokens;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AdminAccountApiDocumentationTest extends ApiDocumentationTestSupport {

    private static final String PATH = "/api/v1/admin/admin-accounts";
    private static final String ADMIN_UUID = "8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b";

    @Test
    void listsAccountsWithDefaultPagination() throws Exception {
        var pageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var admin = mock(Admin.class);
        when(admin.getUuid()).thenReturn(ADMIN_UUID);
        when(admin.getRole()).thenReturn(Admin.Role.SUPER_ADMIN);
        when(admin.getStatus()).thenReturn(Admin.Status.SUSPENDED);
        when(admins.findAllByDeletedAtIsNull(pageable)).thenReturn(new PageImpl<>(List.of(admin)));

        mvc.perform(authenticated("ADMIN")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].adminUuid").value(ADMIN_UUID))
                .andExpect(jsonPath("$.data.items[0].role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.data.items[0].status").value("SUSPENDED"))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andDo(document("admin/admin-accounts/succeeded"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"USER", "OPERATOR"})
    void forbidsNonAdminAccounts(String accountType) throws Exception {
        expectError(mvc.perform(authenticated(accountType)), 403, "FORBIDDEN");
        verifyNoInteractions(admins);
    }

    @Test
    void requiresAuthentication() throws Exception {
        expectError(mvc.perform(get(PATH)), 401, "UNAUTHORIZED");
        verifyNoInteractions(admins);
    }

    @Test
    void rejectsInvalidPagination() throws Exception {
        expectError(mvc.perform(authenticated("ADMIN").param("page", "-1").param("size", "101")),
                400, "VALIDATION_FAILED");
        verifyNoInteractions(admins);
    }

    private MockHttpServletRequestBuilder authenticated(String accountType) {
        return get(PATH).header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", ADMIN_UUID)
                .header("X-Account-Type", accountType);
    }
}
