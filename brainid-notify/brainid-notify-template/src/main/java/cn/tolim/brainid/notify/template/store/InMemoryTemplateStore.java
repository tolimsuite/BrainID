package cn.tolim.brainid.notify.template.store;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import cn.tolim.brainid.notify.core.template.NotificationTemplate;
import cn.tolim.brainid.notify.core.template.TemplateStore;
import cn.tolim.brainid.notify.template.config.NotificationTemplateProperties;

public final class InMemoryTemplateStore implements TemplateStore {

    private final Map<String, NotificationTemplate> templates;

    public InMemoryTemplateStore(NotificationTemplateProperties properties) {
        this.templates = properties.templates().entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        entry -> new NotificationTemplate(entry.getValue().subject(), entry.getValue().body())));
    }

    @Override
    public Optional<NotificationTemplate> find(String templateCode) {
        return Optional.ofNullable(templates.get(templateCode));
    }
}