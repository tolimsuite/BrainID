package cn.tolim.brainid.notify.template.provider;

import java.util.Locale;
import java.util.Optional;

import cn.tolim.brainid.notify.core.template.LocalizedTemplateStore;
import cn.tolim.brainid.notify.core.template.NotificationTemplate;
import cn.tolim.brainid.notify.core.template.TemplateProvider;

public final class DatabaseTemplateProvider implements TemplateProvider {

    private final LocalizedTemplateStore store;

    public DatabaseTemplateProvider(LocalizedTemplateStore store) {
        this.store = store;
    }

    @Override
    public Optional<NotificationTemplate> find(String code, Locale locale) {
        return store.find(code, locale);
    }
}