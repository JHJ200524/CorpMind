package org.nageoffer.corpmind.auth.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.nageoffer.corpmind.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import org.nageoffer.corpmind.auth.infrastructure.persistence.model.RefreshTokenRow;

@Mapper
public interface RefreshTokenMapper extends BaseMapper<RefreshTokenEntity> {

    @Select("""
            SELECT t.domain_id AS domainId,
                   t.token_id AS tokenId,
                   t.family_id AS familyId,
                   t.user_id AS userId,
                   t.token_hash AS tokenHash,
                   t.parent_token_id AS parentTokenId,
                   t.access_jti AS accessJti,
                   t.token_version AS tokenVersion,
                   t.status,
                   t.access_expires_at AS accessExpiresAt,
                   t.expires_at AS expiresAt,
                   t.used_at AS usedAt,
                   t.revoked_at AS revokedAt,
                   f.status AS familyStatus,
                   f.revoked_reason AS familyRevokedReason,
                   f.expires_at AS familyExpiresAt,
                   f.client_id AS clientId,
                   f.device_hash AS deviceHash,
                   f.last_rotated_at AS lastRotatedAt
            FROM auth_refresh_tokens t
            JOIN auth_refresh_token_families f
              ON f.family_id = t.family_id
             AND f.domain_id = t.domain_id
            WHERE t.domain_id = #{domainId}
              AND t.token_hash = #{tokenHash}
            LIMIT 1
            """)
    RefreshTokenRow selectByHash(@Param("domainId") Long domainId,
                                 @Param("tokenHash") String tokenHash);

    @Select("""
            SELECT t.domain_id AS domainId,
                   t.token_id AS tokenId,
                   t.family_id AS familyId,
                   t.user_id AS userId,
                   t.token_hash AS tokenHash,
                   t.parent_token_id AS parentTokenId,
                   t.access_jti AS accessJti,
                   t.token_version AS tokenVersion,
                   t.status,
                   t.access_expires_at AS accessExpiresAt,
                   t.expires_at AS expiresAt,
                   t.used_at AS usedAt,
                   t.revoked_at AS revokedAt,
                   f.status AS familyStatus,
                   f.revoked_reason AS familyRevokedReason,
                   f.expires_at AS familyExpiresAt,
                   f.client_id AS clientId,
                   f.device_hash AS deviceHash,
                   f.last_rotated_at AS lastRotatedAt
            FROM auth_refresh_tokens t
            JOIN auth_refresh_token_families f
              ON f.family_id = t.family_id
             AND f.domain_id = t.domain_id
            WHERE t.domain_id = #{domainId}
              AND t.token_hash = #{tokenHash}
              AND t.status = 'ACTIVE'
              AND f.status = 'ACTIVE'
            LIMIT 1
            """)
    RefreshTokenRow selectActiveByHash(@Param("domainId") Long domainId,
                                       @Param("tokenHash") String tokenHash);

    @Update("""
            UPDATE auth_refresh_tokens
               SET status = 'USED',
                   used_at = #{usedAt},
                   updated_at = #{usedAt}
             WHERE domain_id = #{domainId}
               AND token_id = #{tokenId}
               AND status = 'ACTIVE'
            """)
    int markUsed(@Param("domainId") Long domainId,
                 @Param("tokenId") String tokenId,
                 @Param("usedAt") LocalDateTime usedAt);

    @Update("""
            UPDATE auth_refresh_tokens
               SET status = 'REVOKED',
                   revoked_at = #{revokedAt},
                   updated_at = #{revokedAt}
             WHERE domain_id = #{domainId}
               AND family_id = #{familyId}
               AND status <> 'REVOKED'
            """)
    int revokeFamilyTokens(@Param("domainId") Long domainId,
                           @Param("familyId") String familyId,
                           @Param("revokedAt") LocalDateTime revokedAt);

    @Update("""
            UPDATE auth_refresh_tokens
               SET status = 'REVOKED',
                   revoked_at = #{revokedAt},
                   updated_at = #{revokedAt}
             WHERE domain_id = #{domainId}
               AND token_id = #{tokenId}
               AND status <> 'REVOKED'
            """)
    int revokeToken(@Param("domainId") Long domainId,
                    @Param("tokenId") String tokenId,
                    @Param("revokedAt") LocalDateTime revokedAt);
}
