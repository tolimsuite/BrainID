package cn.tolim.brainid.communal.protocol.saml20.binding;

import freemarker.template.Configuration;
import freemarker.template.Template;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SamlPostBindingTemplateTest {

    @Test
    void resolvesPostBindingTemplateAndEscapesValues() throws Exception {
        Configuration configuration = new Configuration(Configuration.VERSION_2_3_35);
        configuration.setClassLoaderForTemplateLoading(
                getClass().getClassLoader(), "/templates/views");
        Template template = configuration.getTemplate("saml/saml2-post-binding.ftl");

        StringWriter output = new StringWriter();
        template.process(Map.of(
                "action", "https://idp.example/oauth?x=\"1\"",
                "SAMLResponse", "response<&>",
                "RelayState", "state<&>"), output);

        assertThat(output.toString())
                .contains("action=\"https://idp.example/oauth?x=&quot;1&quot;\"")
                .contains("value=\"response&lt;&amp;&gt;\"")
                .contains("name=\"RelayState\"");
    }
}
