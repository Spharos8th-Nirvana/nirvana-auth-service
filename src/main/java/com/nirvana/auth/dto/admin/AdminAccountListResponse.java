package com.nirvana.auth.dto.admin;

import com.nirvana.auth.domain.Admin;
import java.time.LocalDateTime;
import java.util.List;

public record AdminAccountListResponse(List<Item> items, int page, int size, long totalElements) {
    public record Item(String adminUuid, String email, String name, Admin.Role role, Admin.Status status,
                       LocalDateTime createdAt) {
    }
}
