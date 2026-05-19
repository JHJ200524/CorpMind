package org.nageoffer.corpmind.auth.domain.repository;

import java.util.List;
import java.util.Optional;
import org.nageoffer.corpmind.auth.domain.model.AuthUser;

/**
 * 用户读模型仓储（按租户隔离）。
 */
public interface UserRepository {

    /** @return 租户内用户名对应的用户，含密码哈希字段。 */
    Optional<AuthUser> findByDomainAndUsername(Long domainId, String username);

    /** @return 按主键加载用户（刷新令牌场景）。 */
    Optional<AuthUser> findById(Long domainId, Long userId);

    /** @return 用户角色编码列表。 */
    List<String> findRoleCodes(Long domainId, Long userId);
}
