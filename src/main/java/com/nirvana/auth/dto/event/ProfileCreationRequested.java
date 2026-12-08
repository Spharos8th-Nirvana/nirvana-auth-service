package com.nirvana.auth.dto.event;

/**
 * 가입 프로필 생성 요청 이벤트의 payload (AUTH-17·18, Kafka 통합본 1번). Member가 받아 프로필을 만들고 ProfileCreated를 보낸다.
 * 레코드 키는 userUuid다. countryCode는 국가를 고르지 않으면 null이다.
 */
public record ProfileCreationRequested(String userUuid, String name, String countryCode) {
    public static final String TYPE = "ProfileCreationRequested";
    public static final int SCHEMA_VERSION = 1;
}
