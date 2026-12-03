package cn.tolim.brainid.communal.protocol.oauth20.provider.approval.endpoint;

import freemarker.template.Configuration;
import freemarker.template.Template;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthAccessConfirmationTemplateTest {

    @Test
    void resolvesConsentTemplateAndRendersEscapedModel() throws Exception {
        Configuration configuration = new Configuration(Configuration.VERSION_2_3_35);
        configuration.setClassLoaderForTemplateLoading(
                getClass().getClassLoader(), "/templates/views");
        Template template = configuration.getTemplate(
                "authorize/oauth_access_confirmation.ftl");

        Map<String, Object> model = Map.of(
                "client", Map.of("client_id", "<client>"),
                "approvalAction", "/authz/oauth/v20/authorize/approval",
                "oauth_approval", "approval-token",
                "authorizeApproveUri", "https://frontend.example/#/authz/oauth2approve",
                "scopes", Map.of("scope_profile", "false"));
        StringWriter output = new StringWriter();
        template.process(Map.of("model", model), output);

        assertThat(output.toString())
                .contains("&lt;client&gt;")
                .contains("action=\"/authz/oauth/v20/authorize/approval\"")
                .contains("name=\"scope_profile\"")
                .contains("user_oauth_approval");
    }

    @Test
    void resolvesOAuthErrorTemplateAndEscapesMessage() throws Exception {
        Configuration configuration = new Configuration(Configuration.VERSION_2_3_35);
        configuration.setClassLoaderForTemplateLoading(
                getClass().getClassLoader(), "/templates/views");
        Template template = configuration.getTemplate("oauth_error.ftl");

        StringWriter output = new StringWriter();
        template.process(Map.of("message", "<protocol-error>"), output);

        assertThat(output.toString())
                .contains("&lt;protocol-error&gt;")
                .doesNotContain("<protocol-error>");
    }
}
