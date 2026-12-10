package com.nirvana.auth.dto.admin;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.domain.UserAccount;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record AdminMemberListResponse(List<Item> items, int page, int size, long totalElements) {
    public record Item(UUID userUuid, String email, String name, AdminMemberType memberType,
                       UserAccount.SignupType signupType, SocialProvider socialProvider,
                       AdminMemberStatus status, LocalDateTime joinedAt,
                       LocalDateTime withdrawalRequestedAt) {
    }
}
