package cn.tolim.brainid.notify.template.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import cn.tolim.brainid.notify.core.template.LocalizedTemplateStore;
import cn.tolim.brainid.notify.core.template.NotificationTemplate;
import org.junit.jupiter.api.Test;

class DatabaseTemplateProviderTest {

    private static final NotificationTemplate TEMPLATE = new NotificationTemplate("Welcome", "Hello");

    @Test
    void delegatesLookupToLocalizedStore() {
        AtomicReference<String> lastCode = new AtomicReference<>();
        AtomicReference<Locale> lastLocale = new AtomicReference<>();
        LocalizedTemplateStore store = (code, locale) -> {
            lastCode.set(code);
            lastLocale.set(locale);
            return Optional.of(TEMPLATE);
        };
        DatabaseTemplateProvider provider = new DatabaseTemplateProvider(store);

        Optional<NotificationTemplate> found = provider.find("welcome-email", Locale.CANADA_FRENCH);

        assertThat(found).contains(TEMPLATE);
        assertThat(lastCode.get()).isEqualTo("welcome-email");
        assertThat(lastLocale.get()).isEqualTo(Locale.CANADA_FRENCH);
    }

    @Test
    void returnsEmptyWhenStoreHasNoTemplate() {
        DatabaseTemplateProvider provider = new DatabaseTemplateProvider((code, locale) -> Optional.empty());

        assertThat(provider.find("missing", Locale.ROOT)).isEmpty();
    }
}