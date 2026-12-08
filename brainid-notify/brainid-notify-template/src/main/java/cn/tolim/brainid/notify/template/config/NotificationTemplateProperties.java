package cn.tolim.brainid.notify.template.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "brainid.notify")
public record NotificationTemplateProperties(Map<String, Definition> templates) {

    public NotificationTemplateProperties {
        Map<String, Definition> validated = new LinkedHashMap<>();
        if (templates != null) {
            for (Map.Entry<String, Definition> entry : templates.entrySet()) {
                String code = requireCode(entry.getKey());
                validated.put(code, requireDefinition(code, entry.getValue()));
            }
        }
        templates = Map.copyOf(validated);
    }

    private static String requireCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("brainid.notify.templates template code must not be blank");
        }
        return code;
    }

    private static Definition requireDefinition(String code, Definition definition) {
        if (definition == null) {
            throw new IllegalArgumentException("brainid.notify.templates." + code + " must not be null");
        }
        if (definition.body() == null || definition.body().isBlank()) {
            throw new IllegalArgumentException("brainid.notify.templates." + code + ".body must not be blank");
        }
        return definition;
    }

    public record Definition(String subject, String body) {

        public Definition {
            subject = subject == null || subject.isBlank() ? null : subject;
        }
    }
}