package cn.tolim.brainid.communal.protocol.jwt;

import freemarker.template.Configuration;
import freemarker.template.Template;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JwtOAuthTemplateTest {

    @Test
    void resolvesJwtTemplateAndRendersConfiguredToken() throws Exception {
        Configuration configuration = new Configuration(Configuration.VERSION_2_3_35);
        configuration.setClassLoaderForTemplateLoading(
                getClass().getClassLoader(), "/templates/views");
        Template template = configuration.getTemplate("authorize/jwt_oauth_submint.ftl");

        StringWriter output = new StringWriter();
        template.process(Map.of(
                "action", "https://app.example/oauth",
                "token", "header.payload.signature",
                "jwtName", "jwt",
                "tokenType", "post"), output);

        assertThat(output.toString())
                .contains("action=\"https://app.example/oauth\"")
                .contains("name=\"jwt\" value=\"header.payload.signature\"")
                .contains("name=\"tokenType\" value=\"post\"");
    }
}
