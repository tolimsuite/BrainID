package cn.tolim.brainid.communal.data.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@Tag("database")
@Tag("integration")
@ExtendWith(AbstractPostgresDataIntegrationTest.ExternalDatabaseCondition.class)
@SpringJUnitConfig(PostgresTestConfiguration.class)
public abstract class AbstractPostgresDataIntegrationTest {

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clearDataServiceTables() {
        jdbcTemplate.update("delete from brainid_permission_role");
        jdbcTemplate.update("delete from brainid_permission");
        jdbcTemplate.update("delete from brainid_role_member");
        jdbcTemplate.update("delete from brainid_roles");
        jdbcTemplate.update("delete from brainid_group_member");
        jdbcTemplate.update("delete from brainid_groups");
        jdbcTemplate.update("delete from brainid_resources");
        jdbcTemplate.update("delete from brainid_access");
        jdbcTemplate.update("delete from brainid_synchro_association");
        jdbcTemplate.update("delete from brainid_userinfo");
        jdbcTemplate.update("delete from brainid_organizations");
        jdbcTemplate.update("delete from brainid_institutions");
        jdbcTemplate.update("delete from brainid_accounts");
        jdbcTemplate.update("delete from brainid_apps_form_based_details");
        jdbcTemplate.update("delete from brainid_apps");
    }

    static final class ExternalDatabaseCondition implements ExecutionCondition {

        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            return PostgresTestEnvironment.externalDatabaseConfigured()
                    ? ConditionEvaluationResult.enabled(
                            "External PostgreSQL test database is configured")
                    : ConditionEvaluationResult.disabled(
                            "BRAINID_TEST_DATABASE_URL is not configured");
        }
    }
}
