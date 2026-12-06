package cn.tolim.brainid.sso.wsfed;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WsFedFormPostPageTest {

    @Test
    void escapesValuesInFormAttributes() {
        String page = WsFedFormPostPage.render(new WsFedOutcome.FormPost(
                "https://rp.example/callback?a=1&b=2",
                "<t:RequestedSecurityToken>\"x\"</t:RequestedSecurityToken>",
                "\"><script>alert(1)</script>"));

        assertThat(page).contains("action=\"https://rp.example/callback?a=1&amp;b=2\"");
        assertThat(page).contains("name=\"wresult\" value=\""
                + "&lt;t:RequestedSecurityToken&gt;&quot;x&quot;"
                + "&lt;/t:RequestedSecurityToken&gt;\"");
        assertThat(page).contains("name=\"wctx\" value=\""
                + "&quot;&gt;&lt;script&gt;alert(1)&lt;/script&gt;\"");
        assertThat(page).doesNotContain("<script>alert(1)</script>");
        assertThat(page).doesNotContain("\"><script>");
    }

    @Test
    void omitsContextInputWhenRequestHasNoContext() {
        String page = WsFedFormPostPage.render(new WsFedOutcome.FormPost(
                "https://rp.example/callback", "<t:RequestedSecurityToken/>", null));

        assertThat(page).contains("name=\"wresult\"");
        assertThat(page).doesNotContain("name=\"wctx\"");
    }

    @Test
    void autoSubmitsTheFormToTheReplyUrl() {
        String page = WsFedFormPostPage.render(new WsFedOutcome.FormPost(
                "https://rp.example/callback", "<t:RequestedSecurityToken/>", null));

        assertThat(page).contains("method=\"post\"");
        assertThat(page).contains(
                "document.getElementById(\"wsfed-post-binding\").submit();");
    }
}