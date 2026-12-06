package cn.tolim.brainid.communal.protocol.authorize.formbased;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.apps.entity.AppsFormBasedDetails;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;

class FormBasedDefaultAdapterTest {

    @Test
    void fallsBackToBundledViewWhenConfiguredViewIsUnsafeOrMissing() {
        AppsFormBasedDetails details = new AppsFormBasedDetails();
        details.setId("app-1");
        details.setAuthorizeView("../missing");
        Accounts account = new Accounts("user-1", "app-1");
        account.setRelatedUsername("alice");
        account.setRelatedPassword("secret");

        FormBasedDefaultAdapter adapter = new FormBasedDefaultAdapter();
        adapter.setApp(details);
        adapter.setAccount(account);

        ModelAndView modelAndView = adapter.authorize(new ModelAndView());

        assertThat(modelAndView.getViewName()).isEqualTo("authorize/formbased_oauth_submint");
    }
}
