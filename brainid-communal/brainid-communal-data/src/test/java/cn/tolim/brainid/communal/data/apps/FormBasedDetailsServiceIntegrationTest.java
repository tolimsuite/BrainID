package cn.tolim.brainid.communal.data.apps;

import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsFormBasedDetailsService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FormBasedDetailsServiceIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_ID = "inst-form";

    @Autowired
    private AppsFormBasedDetailsService service;

    @Test
    void insertsReadsUpdatesAndDeletesFormBasedDetails() {
        seedApp("form-app");
        AppsFormBasedDetails details = details("form-app");

        assertThat(service.insert(details)).isTrue();
        AppsFormBasedDetails loaded = service.get("form-app");
        assertThat(loaded.getRedirectUri()).isEqualTo("https://example.test/redirect");
        assertThat(loaded.getUsernameMapping()).isEqualTo("username");
        assertThat(loaded.getPasswordMapping()).isEqualTo("password");
        assertThat(loaded.getAuthorizeView()).isEqualTo("formBased");
        assertThat(loaded.getInstId()).isEqualTo(INST_ID);

        loaded.setRedirectUri("https://example.test/updated");
        assertThat(service.update(loaded)).isTrue();
        assertThat(service.get("form-app").getRedirectUri())
                .isEqualTo("https://example.test/updated");

        assertThat(service.delete("form-app")).isTrue();
        assertThat(service.get("form-app")).isNull();
    }

    @Test
    void returnsCachedDetailsForExistingRow() {
        seedApp("cached-form");
        assertThat(service.insert(details("cached-form"))).isTrue();

        assertThat(service.get("cached-form", true).getAuthorizeView())
                .isEqualTo("formBased");
        assertThat(service.get("cached-form", true).getAuthorizeView())
                .isEqualTo("formBased");
    }

    @Test
    void pagesAndBatchDeletesFormBasedDetails() {
        for (int i = 1; i <= 3; i++) {
            String id = "form-page-" + i;
            seedApp(id);
            assertThat(service.insert(details(id))).isTrue();
        }
        AppsFormBasedDetails page = new AppsFormBasedDetails();
        page.setInstId(INST_ID);
        page.setPageNumber(2);
        page.setPageSize(1);
        JpaPageResults<AppsFormBasedDetails> result = service.fetchPageResults(page);
        assertThat(result.getRecords()).isEqualTo(3);
        assertThat(result.getRows()).hasSize(1);

        assertThat(service.deleteBatch(List.of("form-page-1", "form-page-2", "form-page-3")))
                .isTrue();
        assertThat(service.findAll()).isEmpty();
    }

    private void seedApp(String id) {
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, status, visible, issignature, isextendattr,
                     isadapter, sortindex, instid)
                values (?, ?, ?, 1, 1, 0, 0, 0, 0, ?)
                """, id, "App " + id, "https://example.test/" + id, INST_ID);
    }

    private static AppsFormBasedDetails details(String id) {
        AppsFormBasedDetails details = new AppsFormBasedDetails();
        details.setId(id);
        details.setRedirectUri("https://example.test/redirect");
        details.setUsernameMapping("username");
        details.setPasswordMapping("password");
        details.setPasswordAlgorithm("pbkdf2");
        details.setAuthorizeView("formBased");
        details.setInstId(INST_ID);
        return details;
    }
}
