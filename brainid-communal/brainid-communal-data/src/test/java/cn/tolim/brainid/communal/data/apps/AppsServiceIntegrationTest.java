package cn.tolim.brainid.communal.data.apps;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AppsServiceIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_ID = "inst-apps";
    private static final Instant CREATED = Instant.parse("2024-01-02T03:04:05.123Z");
    private static final Instant MODIFIED = Instant.parse("2024-02-03T04:05:06.456Z");

    @Autowired
    private AppsService service;

    @Test
    void insertsReadsUpdatesAndDeletesAppWithByteaAndTimestamps() {
        Apps app = app("app-1", "Contract App", 1, CREATED, MODIFIED);
        app.setIcon(new byte[]{0, 1, 2, (byte) 255});
        app.setIsExtendAttr(1);
        app.setExtendAttr("{\"domain\":\"example\"}");

        assertThat(service.insertApp(app)).isTrue();

        Apps loaded = service.get("app-1");
        assertThat(loaded.getAppName()).isEqualTo("Contract App");
        assertThat(loaded.getIcon()).containsExactly(0, 1, 2, (byte) 255);
        assertThat(loaded.getCreatedDate().toInstant()).isEqualTo(CREATED);
        assertThat(loaded.getModifiedDate().toInstant()).isEqualTo(MODIFIED);
        assertThat(loaded.getIsExtendAttr()).isEqualTo(1);
        assertThat(loaded.getStatus()).isEqualTo(1);

        loaded.setAppName("Updated Contract App");
        loaded.setModifiedDate(Date.from(MODIFIED.plusSeconds(60)));
        assertThat(service.updateApp(loaded)).isTrue();
        assertThat(service.get("app-1").getAppName()).isEqualTo("Updated Contract App");

        loaded.setExtendAttr("{\"domain\":\"updated\"}");
        assertThat(service.updateExtendAttr(loaded)).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "select extendattr from brainid_apps where id = ?", String.class, "app-1"))
                .isEqualTo("{\"domain\":\"updated\"}");

        assertThat(service.delete("app-1")).isTrue();
        assertThat(service.get("app-1")).isNull();
    }

    @Test
    void usesCachedAndUncachedLookup() {
        assertThat(service.insertApp(app("cached-app", "Cached App", 1,
                CREATED, MODIFIED))).isTrue();

        assertThat(service.get("cached-app", true).getAppName()).isEqualTo("Cached App");
        assertThat(service.get("cached-app", true).getAppName()).isEqualTo("Cached App");
        assertThat(service.get("cached-app", false).getAppName()).isEqualTo("Cached App");
    }

    @Test
    void updatingPartialAppPreservesSecretAndSharedPassword() {
        Apps app = app("partial-app", "Partial App", 1, CREATED, MODIFIED);
        app.setSecret("stored-secret");
        app.setSharedPassword("stored-shared-password");
        assertThat(service.insertApp(app)).isTrue();

        Apps patch = new Apps();
        patch.setId("partial-app");
        patch.setAppName("Renamed Partial App");
        patch.setModifiedDate(Date.from(MODIFIED.plusSeconds(60)));
        assertThat(service.updateApp(patch)).isTrue();

        Apps loaded = service.get("partial-app");
        assertThat(loaded.getAppName()).isEqualTo("Renamed Partial App");
        assertThat(loaded.getSecret()).isEqualTo("stored-secret");
        assertThat(loaded.getSharedPassword()).isEqualTo("stored-shared-password");
    }

    @Test
    void invalidateForcesCachedAppReload() {
        assertThat(service.insertApp(app("invalidated-app", "Before Invalidation", 1,
                CREATED, MODIFIED))).isTrue();
        assertThat(service.get("invalidated-app", true).getAppName())
                .isEqualTo("Before Invalidation");
        jdbcTemplate.update("update brainid_apps set appname = ? where id = ?",
                "After Invalidation", "invalidated-app");

        assertThat(service.get("invalidated-app", true).getAppName())
                .isEqualTo("Before Invalidation");
        service.invalidate("invalidated-app");
        assertThat(service.get("invalidated-app", true).getAppName())
                .isEqualTo("After Invalidation");
    }

    @Test
    void pagesAppsInSortOrderWithinInstance() {
        assertThat(service.insertApp(app("app-a", "App A", 1, CREATED, MODIFIED))).isTrue();
        assertThat(service.insertApp(app("app-b", "App B", 2, CREATED, MODIFIED))).isTrue();
        assertThat(service.insertApp(app("app-c", "App C", 3, CREATED, MODIFIED))).isTrue();
        Apps page = new Apps();
        page.setInstId(INST_ID);
        page.setPageNumber(2);
        page.setPageSize(1);

        JpaPageResults<Apps> result = service.fetchPageResults(page);

        assertThat(result.getRecords()).isEqualTo(3);
        assertThat(result.getRows()).extracting(Apps::getId).containsExactly("app-b");
    }

    @Test
    void rejectsDuplicatePrimaryKey() {
        assertThat(service.insertApp(app("duplicate-app", "First", 1, CREATED, MODIFIED))).isTrue();

        assertThatThrownBy(() -> service.insertApp(
                app("duplicate-app", "Second", 2, CREATED, MODIFIED)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Apps app(String id, String name, int sortIndex, Instant created,
                            Instant modified) {
        Apps app = new Apps();
        app.setId(id);
        app.setAppName(name);
        app.setLoginUrl("https://example.test/" + id);
        app.setProtocol("Form_Based");
        app.setCategory("test");
        app.setSortIndex(sortIndex);
        app.setStatus(1);
        app.setVisible(1);
        app.setCreatedBy("integration-test");
        app.setCreatedDate(Timestamp.from(created));
        app.setModifiedBy("integration-test");
        app.setModifiedDate(Timestamp.from(modified));
        app.setInstId(INST_ID);
        return app;
    }
}
