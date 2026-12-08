package cn.tolim.brainid.notify.template.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import cn.tolim.brainid.notify.core.template.NotificationTemplate;
import cn.tolim.brainid.notify.template.support.PostgresNotificationTemplateTestSupport;
import org.junit.jupiter.api.Test;

class MybatisLocalizedTemplateStoreIntegrationTest extends PostgresNotificationTemplateTestSupport {

    @Test
    void prefersExactLocaleOverLanguageTemplate() throws Exception {
        insertTemplate(1L, "welcome-email", "en-US", "Welcome (US)", "Hello from the US");
        insertTemplate(2L, "welcome-email", "en", "Welcome", "Hello");

        assertThat(store.find("welcome-email", Locale.forLanguageTag("en-US")))
                .contains(new NotificationTemplate("Welcome (US)", "Hello from the US"));
    }

    @Test
    void fallsBackToLanguageTemplateWhenExactLocaleIsMissing() throws Exception {
        insertTemplate(1L, "welcome-email", "en", "Welcome", "Hello");

        assertThat(store.find("welcome-email", Locale.forLanguageTag("en-GB")))
                .contains(new NotificationTemplate("Welcome", "Hello"));
    }

    @Test
    void fallsBackToDefaultTemplateWhenLanguageIsMissing() throws Exception {
        insertTemplate(1L, "welcome-email", "und", "Welcome", "Hello");

        assertThat(store.find("welcome-email", Locale.forLanguageTag("fr-CA")))
                .contains(new NotificationTemplate("Welcome", "Hello"));
    }

    @Test
    void findsDefaultTemplateForRootLocale() throws Exception {
        insertTemplate(1L, "welcome-email", "und", "Welcome", "Hello");

        assertThat(store.find("welcome-email", Locale.ROOT))
                .contains(new NotificationTemplate("Welcome", "Hello"));
    }

    @Test
    void keepsTemplateWithoutSubject() throws Exception {
        insertTemplate(1L, "login-code", "und", null, "Your code is {code}");

        assertThat(store.find("login-code", Locale.ROOT))
                .contains(new NotificationTemplate(null, "Your code is {code}"));
    }

    @Test
    void returnsEmptyWhenTemplateCodeIsAbsent() throws Exception {
        insertTemplate(1L, "welcome-email", "und", "Welcome", "Hello");

        assertThat(store.find("login-code", Locale.ROOT)).isEmpty();
    }

    @Test
    void returnsEmptyWhenNoLocaleMatches() throws Exception {
        insertTemplate(1L, "welcome-email", "zh-CN", "欢迎", "你好");

        assertThat(store.find("welcome-email", Locale.forLanguageTag("fr-CA"))).isEmpty();
    }
}