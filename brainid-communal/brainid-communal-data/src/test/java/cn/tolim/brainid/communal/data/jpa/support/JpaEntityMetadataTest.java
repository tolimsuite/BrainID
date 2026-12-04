package cn.tolim.brainid.communal.data.jpa.support;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JpaEntityMetadataTest {

    @Test
    void mapsTableColumnsAndPrimaryKeyFromJpaAnnotations() {
        JpaEntityMetadata metadata = JpaEntityMetadata.of(Apps.class);

        assertThat(metadata.tableName()).isEqualTo("brainid_apps");
        assertThat(metadata.idColumn().column()).isEqualTo("id");
        assertThat(metadata.columnForProperty("appName").column()).isEqualTo("appname");
        assertThat(metadata.columnForProperty("loginUrl").column()).isEqualTo("loginurl");
        assertThat(metadata.columnForProperty("instId").column()).isEqualTo("instid");
    }

    @Test
    void tenantScopedOrganizationAndGroupMemberExposePartitionKey() {
        assertThat(JpaEntityMetadata.of(Organizations.class)
                .columnForProperty("instId").partitionKey()).isTrue();
        assertThat(JpaEntityMetadata.of(GroupMember.class)
                .columnForProperty("instId").partitionKey()).isTrue();
    }
}
