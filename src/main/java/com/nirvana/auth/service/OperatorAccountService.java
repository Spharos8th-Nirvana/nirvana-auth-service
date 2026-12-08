package com.nirvana.auth.service;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.operator.MyOperatorAccountResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로그인한 사찰 운영자 본인의 계정 조회(AUTH-103), 비밀번호 변경(AUTH-104), 이름 변경(AUTH-106). */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperatorAccountService {
    private final OperatorAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;

    /**
     * 운영자 본인의 계정 정보를 돌려준다.
     *
     * @throws BusinessException 계정이 없으면(직원 삭제 등) UNAUTHORIZED
     */
    @Transactional(readOnly = true, timeout = 10)
    public MyOperatorAccountResponse getMyAccount(String operatorUuid) {
        return accounts.findByUuid(operatorUuid)
                .map(MyOperatorAccountResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    /**
     * 운영자 본인의 이름을 앞뒤 공백을 뺀 값으로 바꾸고 저장한 이름을 돌려준다. 형식 검증은 요청 DTO가 한다.
     *
     * @throws BusinessException 계정이 없으면(직원 삭제 등) UNAUTHORIZED
     */
    @Transactional(timeout = 10)
    public String changeName(String operatorUuid, String name) {
        OperatorAccount account = accounts.findByUuidForUpdate(operatorUuid)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        String stripped = name.strip();
        account.changeName(stripped);
        log.info("Operator name changed. operatorUuid={}", operatorUuid);
        return stripped;
    }

    /**
     * 현재 비밀번호를 확인한 뒤 새 비밀번호로 바꾸고, 요청한 브라우저(currentSid)를 뺀 나머지 세션을 끊는다.
     * 일반 회원 비밀번호 변경(AUTH-74)과 같은 순서로, 세션을 먼저 끊고 비밀번호를 저장한다.
     * 세션을 끊지 못하면(Redis 장애 등) 비밀번호도 바꾸지 않는다.
     *
     * @throws BusinessException 계정이 없거나 currentSid가 이 계정의 살아 있는 세션이 아니면 UNAUTHORIZED,
     *                           현재 비밀번호가 틀리면 PASSWORD_MISMATCH
     */
    @Transactional(timeout = 10)
    public void changePassword(String operatorUuid, String currentSid, String currentPassword, String newPassword) {
        OperatorAccount account = accounts.findByUuidForUpdate(operatorUuid)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        String storedHash = account.passwordHash()
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        if (!passwordEncoder.matches(currentPassword, storedHash)) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }

        String newHash = passwordEncoder.encode(newPassword);
        long revoked = sessions.revokeOtherSessions(operatorUuid, currentSid);
        account.changePasswordHash(newHash);
        log.info("Operator password changed. operatorUuid={} revokedSessions={}", operatorUuid, revoked);
    }
}
