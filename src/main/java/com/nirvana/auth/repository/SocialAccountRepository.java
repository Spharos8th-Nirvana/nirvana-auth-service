package com.nirvana.auth.repository;

import java.util.Optional;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.nirvana.auth.domain.SocialProvider;

@Repository
@RequiredArgsConstructor
public class SocialAccountRepository {

    private final JdbcClient jdbc;

    public Optional<String> findAccountUuid(SocialProvider provider, String subject) {
        return jdbc.sql("""
                select a.uuid from userSocialAccounts s join userAccounts a on a.id = s.userId
                where s.provider = :provider and s.providerUserIdActive = :subject
                  and cast(s.providerUserIdActive as binary) = cast(:subject as binary)
                """)
                .param("provider", provider.name()).param("subject", subject)
                .query(String.class).optional();
    }

    public void insert(String linkUuid, String accountUuid, SocialProvider provider, String subject) {
        jdbc.sql("""
                insert into userSocialAccounts (uuid, userId, provider, providerUserId)
                values (:linkUuid, (select id from userAccounts where uuid = :accountUuid), :provider, :subject)
                """)
                .param("linkUuid", linkUuid).param("accountUuid", accountUuid)
                .param("provider", provider.name()).param("subject", subject).update();
    }
}
