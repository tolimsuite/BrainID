package cn.tolim.brainid.notify.core.template;

import java.util.Map;

public interface TemplateRenderer {

    String render(String template, Map<String, String> variables);
}