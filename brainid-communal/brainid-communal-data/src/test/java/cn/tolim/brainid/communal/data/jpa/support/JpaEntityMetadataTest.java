package cn.tolim.brainid.communal.data.jpa.support;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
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
}
