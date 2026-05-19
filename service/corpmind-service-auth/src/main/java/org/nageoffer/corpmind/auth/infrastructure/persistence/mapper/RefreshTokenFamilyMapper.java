package org.nageoffer.corpmind.auth.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.nageoffer.corpmind.auth.infrastructure.persistence.entity.RefreshTokenFamilyEntity;

@Mapper
public interface RefreshTokenFamilyMapper extends BaseMapper<RefreshTokenFamilyEntity> {

    @Update("""
            UPDATE auth_refresh_token_families
               SET status = 'REVOKED',
                   revoked_reason = #{reason},
                   updated_at = #{revokedAt},
                   last_rotated_at = COALESCE(last_rotated_at, #{revokedAt})
             WHERE domain_id = #{domainId}
               AND family_id = #{familyId}
               AND status <> 'REVOKED'
            """)
    int revokeFamily(@Param("domainId") Long domainId,
                     @Param("familyId") String familyId,
                     @Param("reason") String reason,
                     @Param("revokedAt") LocalDateTime revokedAt);

    @Update("""
            UPDATE auth_refresh_token_families
               SET last_rotated_at = #{rotatedAt},
                   updated_at = #{rotatedAt}
             WHERE domain_id = #{domainId}
               AND family_id = #{familyId}
            """)
    int touchRotation(@Param("domainId") Long domainId,
                      @Param("familyId") String familyId,
                      @Param("rotatedAt") LocalDateTime rotatedAt);
}
