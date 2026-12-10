package com.nirvana.auth.service;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.admin.AdminMemberListRequest;
import com.nirvana.auth.dto.admin.AdminMemberListResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.AdminMemberQueryRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminMemberQueryService {

    private final AdminMemberQueryRepository accounts;
    private final MemberProfileNames profiles;

    public AdminMemberListResponse listMembers(AdminMemberListRequest request) {
        var page = accounts.findPage(request);
        var profileIds = page.rows().stream()
                .filter(row -> row.status() != UserAccount.Status.WITHDRAWN)
                .map(AdminMemberQueryRepository.Row::userUuid)
                .toList();
        Map<UUID, String> names = profileIds.isEmpty() ? Map.of() : profiles.findNames(profileIds);
        var items = page.rows().stream()
                .map(row -> toItem(row, names.get(row.userUuid())))
                .toList();
        return new AdminMemberListResponse(items, request.page(), request.size(), page.totalElements());
    }

    public AdminMemberListResponse.Item getMember(UUID userUuid) {
        var row = accounts.findByUuid(userUuid).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        String name = row.status() == UserAccount.Status.WITHDRAWN
                ? null : profiles.findNames(List.of(userUuid)).get(userUuid);
        return toItem(row, name);
    }

    private static AdminMemberListResponse.Item toItem(AdminMemberQueryRepository.Row row, String name) {
        return new AdminMemberListResponse.Item(row.userUuid(), row.email(), name, row.signupType(),
                row.socialProvider(), row.status(), row.joinedAt(), row.withdrawalRequestedAt());
    }
}
