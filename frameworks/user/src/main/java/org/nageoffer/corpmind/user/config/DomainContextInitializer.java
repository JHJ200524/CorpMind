package org.nageoffer.corpmind.user.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.nageoffer.corpmind.user.core.UserContext;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

/**
 * 在数据库事务内执行 {@code SET LOCAL app.domain_id}，配合 PostgreSQL RLS 行级隔离。
 */
public class DomainContextInitializer {

    private final DataSource dataSource;

    /**
     * @param dataSource 当前应用数据源（须与事务绑定连接一致）
     */
    public DomainContextInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** 使用 {@link UserContext#getPrimaryDomainId()} 绑定当前事务的域变量。 */
    public void applyCurrentDomain() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("SET LOCAL app.domain_id requires an active transaction");
        }
        String domainId = UserContext.getPrimaryDomainId();
        applyDomain(domainId);
    }

    /**
     * 在已开启的事务中设置会话级域 ID。
     *
     * @param domainId 租户/域主键字符串
     */
    public void applyDomain(String domainId) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("SET LOCAL app.domain_id requires an active transaction");
        }
        if (!StringUtils.hasText(domainId)) {
            throw new IllegalStateException("domain_id is missing from gateway user context");
        }
        Connection connection = DataSourceUtils.getConnection(dataSource);
        try (PreparedStatement preparedStatement = connection.prepareStatement("SET LOCAL app.domain_id = ?")) {
            preparedStatement.setString(1, domainId);
            preparedStatement.execute();
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to apply app.domain_id session variable", exception);
        }
    }
}
