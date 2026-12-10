package com.nirvana.auth.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.admin.AdminMemberListRequest;
import com.nirvana.auth.dto.admin.AdminMemberStatus;
import com.nirvana.auth.dto.admin.AdminMemberType;
import com.nirvana.auth.repository.AdminMemberQueryRepository.Result;
import com.nirvana.auth.repository.AdminMemberQueryRepository.Row;
import com.nirvana.auth.support.TestInternalTokens;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AdminMemberApiDocumentationTest extends ApiDocumentationTestSupport {

    private static final String PATH = "/api/v1/admin/members";
    private static final UUID MEMBER = UUID.fromString("8b1e6f2a-3c4d-4e5f-9a0b-1c2d3e4f5a6b");
    private static final UUID OPERATOR = UUID.fromString("1c823291-1f67-4e09-9f7a-11d72d9fdc1f");

    @Test
    void queriesFilteredPageAndAddsMemberName() throws Exception {
        var request = new AdminMemberListRequest("example", UserAccount.SignupType.SOCIAL,
                SocialProvider.KAKAO, AdminMemberStatus.ACTIVE, AdminMemberType.USER, 1, 10);
        var row = new Row(MEMBER, "member@example.invalid", null, AdminMemberType.USER,
                UserAccount.SignupType.SOCIAL, SocialProvider.KAKAO, AdminMemberStatus.ACTIVE,
                LocalDateTime.of(2026, 12, 10, 10, 0), null);
        when(adminMembers.findPage(request)).thenReturn(new Result(List.of(row), 11));
        when(memberProfileNames.findNames(List.of(MEMBER))).thenReturn(Map.of(MEMBER, "테스트 회원"));

        mvc.perform(authenticated("ADMIN").param("email", "example").param("signupType", "SOCIAL")
                        .param("socialProvider", "KAKAO").param("status", "ACTIVE").param("memberType", "USER")
                        .param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].userUuid").value(MEMBER.toString()))
                .andExpect(jsonPath("$.data.items[0].name").value("테스트 회원"))
                .andExpect(jsonPath("$.data.items[0].memberType").value("USER"))
                .andExpect(jsonPath("$.data.items[0].socialProvider").value("KAKAO"))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.totalElements").value(11))
                .andDo(document("admin/members/succeeded"));
    }

    @Test
    void queriesOperatorsByMemberTypeAndApprovalStatus() throws Exception {
        var request = new AdminMemberListRequest("", null, null, AdminMemberStatus.PENDING_APPROVAL,
                AdminMemberType.OPERATOR, 0, 20);
        when(adminMembers.findPage(request)).thenReturn(new Result(List.of(operatorRow()), 1));

        mvc.perform(authenticated("ADMIN").param("memberType", "OPERATOR").param("status", "PENDING_APPROVAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].memberType").value("OPERATOR"))
                .andExpect(jsonPath("$.data.items[0].name").value("사찰 운영자"))
                .andExpect(jsonPath("$.data.items[0].signupType").value("GENERAL"))
                .andExpect(jsonPath("$.data.items[0].status").value("PENDING_APPROVAL"));
        verifyNoInteractions(memberProfileNames);
    }

    @Test
    void returnsOperatorDetailWithoutLookingUpGeneralProfile() throws Exception {
        when(adminMembers.findByUuid(OPERATOR)).thenReturn(Optional.of(operatorRow()));

        mvc.perform(authenticated("ADMIN", PATH + "/" + OPERATOR)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberType").value("OPERATOR"))
                .andExpect(jsonPath("$.data.name").value("사찰 운영자"));
        verifyNoInteractions(memberProfileNames);
    }

    @ParameterizedTest
    @ValueSource(strings = {"USER", "OPERATOR"})
    void forbidsNonAdminAccounts(String accountType) throws Exception {
        expectError(mvc.perform(authenticated(accountType)), 403, "FORBIDDEN");
        verifyNoInteractions(adminMembers, memberProfileNames);
    }

    @Test
    void rejectsInvalidPageSize() throws Exception {
        expectError(mvc.perform(authenticated("ADMIN").param("size", "101")), 400, "VALIDATION_FAILED");
        verifyNoInteractions(adminMembers, memberProfileNames);
    }

    @Test
    void returnsMemberDetailsWithWithdrawalRequest() throws Exception {
        var joinedAt = LocalDateTime.of(2026, 12, 1, 10, 0);
        var requestedAt = LocalDateTime.of(2026, 12, 9, 10, 0);
        var row = new Row(MEMBER, "member@example.invalid", null, AdminMemberType.USER,
                UserAccount.SignupType.GENERAL, null, AdminMemberStatus.WITHDRAWN_PENDING, joinedAt, requestedAt);
        when(adminMembers.findByUuid(MEMBER)).thenReturn(Optional.of(row));
        when(memberProfileNames.findNames(List.of(MEMBER))).thenReturn(Map.of(MEMBER, "테스트 회원"));

        mvc.perform(authenticated("ADMIN", PATH + "/" + MEMBER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userUuid").value(MEMBER.toString()))
                .andExpect(jsonPath("$.data.email").value("member@example.invalid"))
                .andExpect(jsonPath("$.data.name").value("테스트 회원"))
                .andExpect(jsonPath("$.data.status").value("WITHDRAWN_PENDING"))
                .andExpect(jsonPath("$.data.withdrawalRequestedAt").value("2026-12-09T10:00:00"))
                .andDo(document("admin/members/detail/succeeded"));
    }

    @Test
    void returnsNotFoundForUnknownMember() throws Exception {
        when(adminMembers.findByUuid(MEMBER)).thenReturn(Optional.empty());
        expectError(mvc.perform(authenticated("ADMIN", PATH + "/" + MEMBER)), 404, "NOT_FOUND");
        verifyNoInteractions(memberProfileNames);
    }

    @Test
    void preservesAnonymityOfWithdrawnMember() throws Exception {
        var row = new Row(MEMBER, null, null, AdminMemberType.USER,
                UserAccount.SignupType.GENERAL, null, AdminMemberStatus.WITHDRAWN,
                LocalDateTime.of(2026, 12, 1, 10, 0), null);
        when(adminMembers.findByUuid(MEMBER)).thenReturn(Optional.of(row));

        mvc.perform(authenticated("ADMIN", PATH + "/" + MEMBER)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("WITHDRAWN"))
                .andExpect(jsonPath("$.data.email").doesNotExist())
                .andExpect(jsonPath("$.data.name").doesNotExist());
        verifyNoInteractions(memberProfileNames);
    }

    private Row operatorRow() {
        return new Row(OPERATOR, "operator@example.invalid", "사찰 운영자", AdminMemberType.OPERATOR,
                UserAccount.SignupType.GENERAL, null, AdminMemberStatus.PENDING_APPROVAL,
                LocalDateTime.of(2026, 12, 10, 9, 0), null);
    }

    @Test
    void forbidsNonAdminDetailRequests() throws Exception {
        expectError(mvc.perform(authenticated("USER", PATH + "/" + MEMBER)), 403, "FORBIDDEN");
        verifyNoInteractions(adminMembers, memberProfileNames);
    }

    private MockHttpServletRequestBuilder authenticated(String accountType) {
        return authenticated(accountType, PATH);
    }

    private MockHttpServletRequestBuilder authenticated(String accountType, String path) {
        return get(path).header("X-Internal-Token", TestInternalTokens.SECRET)
                .header("X-User-Id", "5d6acd75-b9bd-4dbc-850a-247fc5c0b549")
                .header("X-Account-Type", accountType);
    }
}
