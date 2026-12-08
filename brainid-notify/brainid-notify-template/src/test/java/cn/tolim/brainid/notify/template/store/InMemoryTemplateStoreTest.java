package cn.tolim.brainid.notify.template.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

import cn.tolim.brainid.notify.core.template.NotificationTemplate;
import cn.tolim.brainid.notify.template.config.NotificationTemplateProperties;
import cn.tolim.brainid.notify.template.config.NotificationTemplateProperties.Definition;
import org.junit.jupiter.api.Test;

class InMemoryTemplateStoreTest {

    @Test
    void findsTemplateByExactCode() {
        InMemoryTemplateStore store = new InMemoryTemplateStore(new NotificationTemplateProperties(Map.of(
                "welcome-email", new Definition("Welcome {name}", "Hello {name}"),
                "login-code", new Definition(null, "Your code is {code}"))));

        assertThat(store.find("welcome-email"))
                .contains(new NotificationTemplate("Welcome {name}", "Hello {name}"));
        assertThat(store.find("login-code")).contains(new NotificationTemplate(null, "Your code is {code}"));
    }

    @Test
    void returnsEmptyWhenCodeIsAbsent() {
        InMemoryTemplateStore store = new InMemoryTemplateStore(new NotificationTemplateProperties(Map.of(
                "welcome-email", new Definition(null, "Hello {name}"))));

        assertThat(store.find("login-code")).isEmpty();
    }

    @Test
    void keepsTemplatesWhenSourceMapChangesAfterConstruction() {
        Map<String, Definition> templates = new HashMap<>();
        templates.put("welcome-email", new Definition(null, "Hello"));
        InMemoryTemplateStore store = new InMemoryTemplateStore(new NotificationTemplateProperties(templates));

        templates.put("login-code", new Definition(null, "Your code is {code}"));
        templates.remove("welcome-email");

        assertThat(store.find("welcome-email")).isPresent();
        assertThat(store.find("login-code")).isEmpty();
    }
}