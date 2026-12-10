package com.nirvana.auth.repository;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.admin.AdminMemberListRequest;
import com.nirvana.auth.dto.admin.AdminMemberStatus;
import com.nirvana.auth.dto.admin.AdminMemberType;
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
    private static final String USERS = """
            select 'USER' as memberType, account.id, account.uuid, account.emailActive as email,
                   null as name, account.signupType, account.status, account.createdAt as joinedAt,
                   account.withdrawalRequestedAt, %s as socialProvider
            from userAccounts account
            """.formatted(SOCIAL_PROVIDER);
    private static final String OPERATORS = """
            select 'OPERATOR' as memberType, account.id, account.uuid, account.email,
                   account.name, 'GENERAL' as signupType, account.status, account.createdAt as joinedAt,
                   null as withdrawalRequestedAt, null as socialProvider
            from operatorAccounts account
            """;
    private static final String ALL_MEMBERS = " from (" + USERS + " union all " + OPERATORS + ") listed";
    private static final String FILTER = ALL_MEMBERS + """
             where (:email = '' or locate(:email, listed.email) > 0)
               and (:signupType = '' or listed.signupType = :signupType)
               and (:status = '' or listed.status = :status)
               and (:socialProvider = '' or listed.socialProvider = :socialProvider)
               and (:memberType = '' or listed.memberType = :memberType)
            """;

    private final JdbcClient jdbc;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Result findPage(AdminMemberListRequest request) {
        long total = bindFilters("select count(*) " + FILTER, request).query(Long.class).single();
        long offset = (long) request.page() * request.size();
        if (offset >= total) {
            return new Result(List.of(), total);
        }
        var rows = bindFilters("select listed.* " + FILTER
                + " order by listed.joinedAt desc, listed.memberType, listed.id desc limit :size offset :offset",
                request)
                .param("size", request.size()).param("offset", offset)
                .query(AdminMemberQueryRepository::mapRow).list();
        return new Result(rows, total);
    }

    public Optional<Row> findByUuid(UUID userUuid) {
        return jdbc.sql(USERS + " where account.uuid = :uuid union all "
                        + OPERATORS + " where account.uuid = :uuid")
                .param("uuid", userUuid.toString())
                .query(AdminMemberQueryRepository::mapRow).optional();
    }

    private static Row mapRow(ResultSet rs, int rowNum) throws SQLException {
        var provider = rs.getString("socialProvider");
        return new Row(UUID.fromString(rs.getString("uuid")), rs.getString("email"), rs.getString("name"),
                AdminMemberType.valueOf(rs.getString("memberType")),
                UserAccount.SignupType.valueOf(rs.getString("signupType")),
                provider == null ? null : SocialProvider.valueOf(provider),
                AdminMemberStatus.valueOf(rs.getString("status")),
                rs.getObject("joinedAt", LocalDateTime.class),
                rs.getObject("withdrawalRequestedAt", LocalDateTime.class));
    }

    private JdbcClient.StatementSpec bindFilters(String sql, AdminMemberListRequest request) {
        return jdbc.sql(sql).param("email", request.email())
                .param("signupType", request.signupType() == null ? "" : request.signupType().name())
                .param("socialProvider", request.socialProvider() == null ? "" : request.socialProvider().name())
                .param("memberType", request.memberType() == null ? "" : request.memberType().name())
                .param("status", request.status() == null ? "" : request.status().name());
    }

    public record Result(List<Row> rows, long totalElements) {
    }

    public record Row(UUID userUuid, String email, String name, AdminMemberType memberType,
                      UserAccount.SignupType signupType, SocialProvider socialProvider, AdminMemberStatus status,
                      LocalDateTime joinedAt,
                      LocalDateTime withdrawalRequestedAt) {
    }
}
