package cn.tolim.brainid.communal.data.notification;

import cn.tolim.brainid.communal.core.error.ValidationException;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TemplateRenderer {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z0-9_]+)}");

    public String render(String template, Map<String, String> variables) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder rendered = new StringBuilder(template.length());
        Set<String> unknown = new LinkedHashSet<>();
        while (matcher.find()) {
            String name = matcher.group(1);
            String value = variables.get(name);
            if (value == null) {
                unknown.add(name);
                continue;
            }
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(rendered);
        if (!unknown.isEmpty()) {
            throw new ValidationException("TEMPLATE_VARIABLE_UNKNOWN",
                    "Unknown template variables: " + String.join(", ", unknown));
        }
        return rendered.toString();
    }
}