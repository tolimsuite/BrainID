package cn.tolim.brainid.communal.data.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import org.junit.jupiter.api.Test;

class DataPropertiesTest {

    @Test
    void acceptsLowestNodeId() {
        DataProperties properties = new DataProperties(0, false, null);

        assertThat(properties.nodeId()).isZero();
    }

    @Test
    void acceptsHighestNodeId() {
        DataProperties properties = new DataProperties(1023, false, null);

        assertThat(properties.nodeId()).isEqualTo(1023);
    }

    @Test
    void rejectsNodeIdBelowRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DataProperties(-1, false, null))
                .withMessage("brainid.data.nodeId must be between 0 and 1023: -1");
    }

    @Test
    void rejectsNodeIdAboveRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DataProperties(1024, false, null))
                .withMessage("brainid.data.nodeId must be between 0 and 1023: 1024");
    }

    @Test
    void disablesSqlLoggingAndTenantPermissionByDefault() {
        DataProperties properties = new DataProperties(7, false, null);

        assertThat(properties.sqlLogging()).isFalse();
        assertThat(properties.permission().enabled()).isFalse();
        assertThat(properties.permission().tenantTables()).isEmpty();
    }

    @Test
    void normalizesTenantTableNames() {
        DataProperties.Permission permission =
                new DataProperties.Permission(true, List.of("BrainID_Accounts", "brainid_clients", "brainid_accounts"));

        assertThat(permission.tenantTables()).containsExactly("brainid_accounts", "brainid_clients");
    }

    @Test
    void rejectsEnabledPermissionWithoutTenantTables() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DataProperties.Permission(true, List.of()))
                .withMessage("brainid.data.permission.tenant-tables must name at least one table when enabled");
    }

    @Test
    void rejectsBlankTenantTableName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DataProperties.Permission(true, List.of(" ")))
                .withMessage("brainid.data.permission.tenant-tables must not contain blank table names");
    }
}