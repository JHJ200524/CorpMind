package org.nageoffer.corpmind.auth.infrastructure.persistence.repository;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.nageoffer.corpmind.auth.domain.model.AuthUser;
import org.nageoffer.corpmind.auth.domain.repository.UserRepository;
import org.nageoffer.corpmind.auth.infrastructure.persistence.mapper.UserAuthMapper;
import org.nageoffer.corpmind.auth.infrastructure.persistence.model.UserAuthRow;
import org.springframework.stereotype.Repository;

@Repository
public class MybatisUserRepository implements UserRepository {

    private final UserAuthMapper userAuthMapper;

    public MybatisUserRepository(UserAuthMapper userAuthMapper) {
        this.userAuthMapper = userAuthMapper;
    }

    @Override
    public Optional<AuthUser> findByDomainAndUsername(Long domainId, String username) {
        return Optional.ofNullable(userAuthMapper.selectByDomainAndUsername(domainId, username))
                .map(this::toDomain);
    }

    @Override
    public Optional<AuthUser> findById(Long domainId, Long userId) {
        return Optional.ofNullable(userAuthMapper.selectById(domainId, userId))
                .map(this::toDomain);
    }

    @Override
    public List<String> findRoleCodes(Long domainId, Long userId) {
        return userAuthMapper.selectRoleCodes(domainId, userId);
    }

    private AuthUser toDomain(UserAuthRow row) {
        return AuthUser.builder()
                .id(row.getId())
                .domainId(row.getDomainId())
                .username(row.getUsername())
                .displayName(row.getDisplayName())
                .email(row.getEmail())
                .avatarUrl(row.getAvatarUrl())
                .deptId(row.getDeptId())
                .userStatus(row.getUserStatus())
                .passwordCredentialStatus(row.getPasswordCredentialStatus())
                .passwordHash(row.getPasswordHash())
                .tokenVersion(row.getTokenVersion())
                .createdAt(row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant(ZoneOffset.UTC))
                .build();
    }
}
