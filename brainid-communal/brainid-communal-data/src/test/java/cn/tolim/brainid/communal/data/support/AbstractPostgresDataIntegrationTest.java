package cn.tolim.brainid.communal.data.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@Tag("database")
@Tag("integration")
@SpringJUnitConfig(PostgresTestConfiguration.class)
public abstract class AbstractPostgresDataIntegrationTest {

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clearDataServiceTables() {
        jdbcTemplate.update("delete from brainid_data_policy");
        jdbcTemplate.update("delete from brainid_authz_version");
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
}
