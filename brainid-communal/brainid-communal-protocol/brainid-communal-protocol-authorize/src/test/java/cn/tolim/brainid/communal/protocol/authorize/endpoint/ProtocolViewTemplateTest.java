package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import freemarker.template.Configuration;
import freemarker.template.Template;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProtocolViewTemplateTest {

    private static final Configuration CONFIGURATION = new Configuration(Configuration.VERSION_2_3_35);

    static {
        CONFIGURATION.setClassLoaderForTemplateLoading(
                ProtocolViewTemplateTest.class.getClassLoader(), "/templates/views");
    }

    @Test
    void resolvesAllStaticAuthorizeViews() throws Exception {
        for (String view : new String[]{
                "authorize/formbased_oauth_submint.ftl",
                "authorize/formbased_redirect_submint.ftl",
                "authorize/formbased_redirect_post_submint.ftl",
                "authorize/formbased_163email_oauth_submint.ftl",
                "authorize/tokenbased_oauth_submint.ftl",
                "authorize/cas_oauth_submint.ftl",
                "authorize/redirect_oauth_submit.ftl",
                "authorize/protected/forward.ftl",
                "authorize/authorize_refused.ftl"}) {
            assertThat(CONFIGURATION.getTemplate(view)).isNotNull();
        }
    }

    @Test
    void escapesConfiguredRedirectTargetsInEveryView() throws Exception {
        String malicious = "https://example.test/?x=\"><script>alert(1)</script>";

        for (String view : new String[]{
                "authorize/formbased_oauth_submint.ftl",
                "authorize/formbased_redirect_submint.ftl",
                "authorize/formbased_redirect_post_submint.ftl",
                "authorize/formbased_163email_oauth_submint.ftl",
                "authorize/tokenbased_oauth_submint.ftl"}) {
            String output = render(view, Map.of(
                    "action", malicious,
                    "username", "user",
                    "password", "password",
                    "email", "user@example.test",
                    "token", "token-value"));
            assertThat(output)
                    .as(view)
                    .contains("&quot;&gt;&lt;script&gt;alert(1)&lt;/script&gt;")
                    .doesNotContain(malicious);
        }

        String redirectOutput = render("authorize/redirect_oauth_submit.ftl",
                Map.of("redirect_uri", malicious));
        assertThat(redirectOutput)
                .contains("url=https://example.test/?x=&quot;&gt;&lt;script&gt;alert(1)&lt;/script&gt;")
                .doesNotContain(malicious);

        String protectedOutput = render("authorize/protected/forward.ftl",
                Map.of("action", "/authz/protected", "redirect_uri", malicious));
        assertThat(protectedOutput)
                .contains("value=\"https://example.test/?x=&quot;&gt;&lt;script&gt;alert(1)&lt;/script&gt;\"")
                .doesNotContain(malicious);
    }

    private String render(String view, Map<String, Object> model) throws Exception {
        Template template = CONFIGURATION.getTemplate(view);
        StringWriter output = new StringWriter();
        template.process(model, output);
        return output.toString();
    }
}
