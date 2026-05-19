package org.nageoffer.corpmind.auth.infrastructure.persistence.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.nageoffer.corpmind.auth.infrastructure.persistence.model.UserAuthRow;

@Mapper
public interface UserAuthMapper {

    @Select("""
            SELECT u.id,
                   u.domain_id AS domainId,
                   u.username,
                   u.display_name AS displayName,
                   u.email,
                   CAST(u.profile_json ->> 'avatarUrl' AS VARCHAR) AS avatarUrl,
                   CAST(u.profile_json ->> 'deptId' AS VARCHAR) AS deptId,
                   u.status AS userStatus,
                   c.status AS passwordCredentialStatus,
                   c.password_hash AS passwordHash,
                   c.password_version AS tokenVersion,
                   u.created_at AS createdAt
            FROM users u
            JOIN user_password_credentials c
              ON c.user_id = u.id
             AND c.domain_id = u.domain_id
            WHERE u.domain_id = #{domainId}
              AND u.username = #{username}
            LIMIT 1
            """)
    UserAuthRow selectByDomainAndUsername(@Param("domainId") Long domainId,
                                          @Param("username") String username);

    @Select("""
            SELECT u.id,
                   u.domain_id AS domainId,
                   u.username,
                   u.display_name AS displayName,
                   u.email,
                   CAST(u.profile_json ->> 'avatarUrl' AS VARCHAR) AS avatarUrl,
                   CAST(u.profile_json ->> 'deptId' AS VARCHAR) AS deptId,
                   u.status AS userStatus,
                   c.status AS passwordCredentialStatus,
                   c.password_hash AS passwordHash,
                   c.password_version AS tokenVersion,
                   u.created_at AS createdAt
            FROM users u
            JOIN user_password_credentials c
              ON c.user_id = u.id
             AND c.domain_id = u.domain_id
            WHERE u.domain_id = #{domainId}
              AND u.id = #{userId}
            LIMIT 1
            """)
    UserAuthRow selectById(@Param("domainId") Long domainId,
                           @Param("userId") Long userId);

    @Select("""
            SELECT r.role_code
            FROM user_roles ur
            JOIN roles r
              ON r.id = ur.role_id
             AND r.domain_id = ur.domain_id
            WHERE ur.domain_id = #{domainId}
              AND ur.user_id = #{userId}
            ORDER BY r.id
            """)
    List<String> selectRoleCodes(@Param("domainId") Long domainId,
                                 @Param("userId") Long userId);
}
