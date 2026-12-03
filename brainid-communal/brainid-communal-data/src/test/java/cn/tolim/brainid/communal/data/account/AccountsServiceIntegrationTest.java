package cn.tolim.brainid.communal.data.account;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountsServiceIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_ID = "inst-accounts";

    @Autowired
    private AccountsService service;

    @Test
    void createsUpdatesQueriesAndDeletesAccount() {
        Accounts account = account("account-user", "app-one", "related-one");

        assertThat(service.insert(account)).isTrue();
        assertThat(account.getId()).isNotBlank();

        Accounts loaded = service.get(account.getId());
        assertThat(loaded.getUsername()).isEqualTo("account-user");
        assertThat(loaded.getDisplayName()).isEqualTo("Account User");
        assertThat(loaded.getAppId()).isEqualTo("app-one");
        assertThat(loaded.getStatus()).isZero();
        assertThat(service.queryByAppIdAndAccount("app-one", "related-one"))
                .extracting(Accounts::getId)
                .containsExactly(account.getId());

        loaded.setDisplayName("Updated Account");
        loaded.setStatus(1);
        assertThat(service.update(loaded)).isTrue();
        assertThat(service.get(account.getId()).getDisplayName()).isEqualTo("Updated Account");
        assertThat(service.updateStatus(loaded)).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "select status from brainid_accounts where id = ?", Integer.class, account.getId()))
                .isEqualTo(1);

        assertThat(service.delete(account.getId())).isTrue();
        assertThat(service.get(account.getId())).isNull();
    }

    @Test
    void rejectsDuplicateNaturalKey() {
        assertThat(service.insert(account("duplicate", "app-one", "related"))).isTrue();

        assertThatThrownBy(() -> service.insert(account("duplicate", "app-one", "related")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void pagesAccountsWithinInstance() {
        insert("page-1", 1);
        insert("page-2", 2);
        insert("page-3", 3);
        Accounts page = new Accounts();
        page.setInstId(INST_ID);
        page.setPageNumber(2);
        page.setPageSize(1);

        JpaPageResults<Accounts> result = service.fetchPageResults(page);

        assertThat(result.getPage()).isEqualTo(2);
        assertThat(result.getRecords()).isEqualTo(3);
        assertThat(result.getRows()).hasSize(1);
    }

    private void insert(String username, int sequence) {
        Accounts account = account(username, "app-" + sequence, "related-" + sequence);
        assertThat(service.insert(account)).isTrue();
    }

    private static Accounts account(String username, String appId, String relatedUsername) {
        Accounts account = new Accounts();
        account.setUserId("user-" + username);
        account.setUsername(username);
        account.setDisplayName("Account User");
        account.setAppId(appId);
        account.setAppName("Application " + appId);
        account.setRelatedUsername(relatedUsername);
        account.setRelatedPassword("encrypted-password");
        account.setCreateType("manual");
        account.setStrategyName("default");
        account.setStatus(0);
        account.setInstId(INST_ID);
        return account;
    }
}
