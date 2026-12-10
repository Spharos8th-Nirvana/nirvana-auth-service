package com.nirvana.auth.service;

import com.nirvana.auth.domain.UserAccount.Status;
import com.nirvana.auth.dto.admin.AdminMemberRestrictionRequest.Action;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminMemberRestrictionService {

    private final UserAccountRepository accounts;
    private final SessionService sessions;

    @Transactional(timeout = 10)
    public Status changeRestriction(UUID userUuid, Action action) {
        String accountUuid = userUuid.toString();
        Status current = accounts.findByUuidForUpdate(accountUuid)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND)).getStatus();
        boolean suspend = action == Action.SUSPEND;
        Status next = suspend ? Status.SUSPENDED : Status.ACTIVE;
        if (current == next) {
            return current;
        }
        Status expected = suspend ? Status.ACTIVE : Status.SUSPENDED;
        if (current != expected) {
            throw new BusinessException(ErrorCode.MEMBER_RESTRICTION_STATUS_CONFLICT);
        }
        accounts.updateStatus(accountUuid, current, next);
        if (suspend) {
            sessions.revokeAllSessions(accountUuid);
        }
        return next;
    }
}
