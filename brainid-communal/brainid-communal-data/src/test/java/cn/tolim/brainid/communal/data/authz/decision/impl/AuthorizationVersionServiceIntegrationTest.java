package cn.tolim.brainid.communal.data.authz.decision.impl;

import cn.tolim.brainid.communal.data.authz.data.AuthzVersionMapper;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersion;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIf("cn.tolim.brainid.communal.data.support.PostgresTestEnvironment#externalDatabaseConfigured")
@Tag("database")
class AuthorizationVersionServiceIntegrationTest
        extends AbstractPostgresDataIntegrationTest {

    private static final String INST_ID = "inst-version";
    private static final String APP_ID = "app-version";

    @Autowired
    private AuthzVersionMapper mapper;

    private AuthorizationVersionServiceImpl service;
    private TransactionTemplate transactions;

    @BeforeEach
    void setUp() {
        service = new AuthorizationVersionServiceImpl(
                mapper, Duration.ofSeconds(1));
        transactions = new TransactionTemplate(
                new DataSourceTransactionManager(jdbcTemplate.getDataSource()));
    }

    @Test
    void missingVersionFailsClosedWithoutInitializingRows() {
        assertThatThrownBy(() -> service.read(INST_ID, APP_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Authorization version was not found");

        assertThat(countRows()).isZero();
    }

    @Test
    void rollbackDoesNotKeepVersionBump() {
        assertThatThrownBy(() -> transactions.executeWithoutResult(status -> {
            assertThat(service.bumpAll(INST_ID, APP_ID))
                    .isEqualTo(new AuthorizationVersion(1, 1));
            throw new IllegalStateException("roll back authorization write");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(countRows()).isZero();
        assertThatThrownBy(() -> service.read(INST_ID, APP_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Authorization version was not found");
    }

    @Test
    void commitKeepsTenantAndApplicationVersions() {
        AuthorizationVersion first = transactions.execute(
                status -> service.bumpAll(INST_ID, APP_ID));
        AuthorizationVersion second = transactions.execute(
                status -> service.bumpApp(INST_ID, APP_ID));

        assertThat(first).isEqualTo(new AuthorizationVersion(1, 1));
        assertThat(second).isEqualTo(new AuthorizationVersion(1, 2));
        assertThat(countRows()).isEqualTo(2);
    }

    private int countRows() {
        return jdbcTemplate.queryForObject("""
                select count(*) from brainid_authz_version
                where instid = ? and scopeid in (?, ?)
                """, Integer.class, INST_ID, INST_ID, APP_ID);
    }
}
