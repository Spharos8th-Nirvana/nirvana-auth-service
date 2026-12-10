package com.nirvana.auth.repository;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.admin.AdminMemberListRequest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class AdminMemberQueryRepository {

    private static final String SOCIAL_PROVIDER = """
            case when account.signupType = 'SOCIAL' then (
                select social.provider from userSocialAccounts social
                where social.userIdActive = account.id
                order by social.createdAt, social.id limit 1
            ) end
            """;
    private static final String FILTER = """
            from userAccounts account
            where (:email = '' or locate(:email, account.emailActive) > 0)
              and (:signupType = '' or account.signupType = :signupType)
              and (:status = '' or account.status = :status)
              and (:socialProvider = '' or (%s) = :socialProvider)
            """.formatted(SOCIAL_PROVIDER);
    private static final String SELECT = """
            select account.uuid, account.emailActive as email, account.signupType, account.status,
                   account.createdAt as joinedAt, account.withdrawalRequestedAt,
                   %s as socialProvider
            """.formatted(SOCIAL_PROVIDER);

    private final JdbcClient jdbc;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Result findPage(AdminMemberListRequest request) {
        long total = bindFilters("select count(*) " + FILTER, request).query(Long.class).single();
        long offset = (long) request.page() * request.size();
        if (offset >= total) {
            return new Result(List.of(), total);
        }
        var rows = bindFilters(SELECT + FILTER
                + " order by account.createdAt desc, account.id desc limit :size offset :offset", request)
                .param("size", request.size()).param("offset", offset)
                .query(AdminMemberQueryRepository::mapRow).list();
        return new Result(rows, total);
    }

    public Optional<Row> findByUuid(UUID userUuid) {
        return jdbc.sql(SELECT + " from userAccounts account where account.uuid = :uuid")
                .param("uuid", userUuid.toString())
                .query(AdminMemberQueryRepository::mapRow).optional();
    }

    private static Row mapRow(ResultSet rs, int rowNum) throws SQLException {
        var provider = rs.getString("socialProvider");
        return new Row(UUID.fromString(rs.getString("uuid")), rs.getString("email"),
                UserAccount.SignupType.valueOf(rs.getString("signupType")),
                provider == null ? null : SocialProvider.valueOf(provider),
                UserAccount.Status.valueOf(rs.getString("status")),
                rs.getObject("joinedAt", LocalDateTime.class),
                rs.getObject("withdrawalRequestedAt", LocalDateTime.class));
    }

    private JdbcClient.StatementSpec bindFilters(String sql, AdminMemberListRequest request) {
        return jdbc.sql(sql).param("email", request.email())
                .param("signupType", request.signupType() == null ? "" : request.signupType().name())
                .param("socialProvider", request.socialProvider() == null ? "" : request.socialProvider().name())
                .param("status", request.status() == null ? "" : request.status().name());
    }

    public record Result(List<Row> rows, long totalElements) {
    }

    public record Row(UUID userUuid, String email, UserAccount.SignupType signupType,
                      SocialProvider socialProvider, UserAccount.Status status, LocalDateTime joinedAt,
                      LocalDateTime withdrawalRequestedAt) {
    }
}
