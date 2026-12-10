package com.nirvana.auth.service;

import com.nirvana.auth.domain.Admin;
import com.nirvana.auth.dto.admin.AdminAccountListResponse;
import com.nirvana.auth.repository.AdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAccountQueryService {

    private final AdminRepository admins;

    @Transactional(readOnly = true)
    public AdminAccountListResponse listAccounts(int page, int size) {
        Page<Admin> accounts = admins.findAllByDeletedAtIsNull(
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        var items = accounts.map(admin -> new AdminAccountListResponse.Item(admin.getUuid(), admin.getEmail(),
                admin.getName(), admin.getRole(), admin.getStatus(), admin.getCreatedAt())).getContent();
        return new AdminAccountListResponse(items, page, size, accounts.getTotalElements());
    }
}
