package cn.tolim.brainid.notify.template.render;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cn.tolim.brainid.notify.core.template.TemplateRenderer;

public final class PlaceholderTemplateRenderer implements TemplateRenderer {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([a-zA-Z0-9_.-]+)}");

    @Override
    public String render(String template, Map<String, String> variables) {
        if (template == null) {
            throw new IllegalArgumentException("template must not be null");
        }
        if (variables == null) {
            throw new IllegalArgumentException("variables must not be null");
        }
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuilder rendered = new StringBuilder();
        while (matcher.find()) {
            String placeholder = matcher.group(1);
            String value = variables.get(placeholder);
            if (value == null) {
                throw new IllegalArgumentException("unknown template placeholder: " + placeholder);
            }
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(rendered);
        return rendered.toString();
    }
}