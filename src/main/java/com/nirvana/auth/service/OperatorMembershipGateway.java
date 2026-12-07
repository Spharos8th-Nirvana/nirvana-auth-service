package com.nirvana.auth.service;

import java.util.Optional;

/** Member가 가진 운영자 소속 사찰과 역할 (AUTH-34, MEM-21). */
public interface OperatorMembershipGateway {

    /**
     * @return 소속이 없으면(직원 해제, 사찰 등록 전) 빈 값
     * @throws com.nirvana.auth.exception.BusinessException Member를 부를 수 없으면 SERVICE_UNAVAILABLE
     */
    Optional<Membership> find(String operatorUuid);

    record Membership(String operatorUuid, String templeUuid, String role) {
        public boolean isOwner() {
            return "OWNER".equals(role);
        }
    }
}
