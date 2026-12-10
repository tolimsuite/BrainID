package cn.tolim.brainid.core.configuration;

import io.swagger.v3.oas.models.Operation;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
    name = "springdoc.api-docs.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class TagNameConfiguration {

  private static final Pattern KEBAB_CASE = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)+");

  private static final List<String> HANDLER_SUFFIXES =
      List.of("controller", "endpoint", "entrypoint");

  @Bean
  GlobalOpenApiCustomizer stableTagNames() {
    return openApi -> {
      if (openApi.getPaths() != null) {
        openApi.getPaths().values().forEach(
            pathItem -> pathItem.readOperations().forEach(this::normalizeOperation));
      }
      if (openApi.getTags() != null) {
        openApi.getTags().forEach(tag -> tag.setName(displayName(tag.getName())));
      }
    };
  }

  private void normalizeOperation(Operation operation) {
    List<String> tags = operation.getTags();
    if (tags == null) {
      return;
    }
    operation.setTags(tags.stream().map(TagNameConfiguration::displayName).distinct().toList());
  }

  static String displayName(String tagName) {
    if (tagName == null || !KEBAB_CASE.matcher(tagName).matches()) {
      return tagName;
    }
    List<String> words = new ArrayList<>(List.of(tagName.split("-")));
    if (words.size() > 1 && HANDLER_SUFFIXES.contains(words.get(words.size() - 1))) {
      words.remove(words.size() - 1);
    }
    StringBuilder display = new StringBuilder();
    for (int index = 0; index < words.size(); index++) {
      if (index > 0) {
        display.append(' ');
      }
      String word =
          index == 0 ? capitalize(words.get(index)) : words.get(index).toLowerCase(Locale.ROOT);
      display.append(word);
    }
    return display.toString();
  }

  private static String capitalize(String value) {
    if (value.isEmpty()) {
      return value;
    }
    return Character.toUpperCase(value.charAt(0)) + value.substring(1);
  }
}
