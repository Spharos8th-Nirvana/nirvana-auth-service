package com.nirvana.auth.dto.admin;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.domain.UserAccount;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record AdminMemberListResponse(List<Item> items, int page, int size, long totalElements) {
    public record Item(UUID userUuid, String email, String name, UserAccount.SignupType signupType,
                       SocialProvider socialProvider, UserAccount.Status status, LocalDateTime joinedAt,
                       LocalDateTime withdrawalRequestedAt) {
    }
}
