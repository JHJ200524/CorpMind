package org.nageoffer.corpmind.user.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.nageoffer.corpmind.user.core.UserContext;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

public class DomainContextInitializer {

    private final DataSource dataSource;

    public DomainContextInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void applyCurrentDomain() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("SET LOCAL app.domain_id requires an active transaction");
        }
        String domainId = UserContext.getPrimaryDomainId();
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
