package cn.tolim.brainid.communal.data.notification;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

class TemplateRendererTest {

    private final TemplateRenderer renderer = new TemplateRenderer();

    @Test
    void replacesKnownPlaceholders() {
        String rendered = renderer.render("Hello ${name}, your code is ${code}",
                Map.of("name", "Alice", "code", "123456"));

        assertThat(rendered).isEqualTo("Hello Alice, your code is 123456");
    }

    @Test
    void keepsTemplatesWithoutPlaceholdersUntouched() {
        String rendered = renderer.render("Plain notification", Map.of());

        assertThat(rendered).isEqualTo("Plain notification");
    }

    @Test
    void rejectsUnknownPlaceholders() {
        Throwable thrown = catchThrowable(() -> renderer.render("Hello ${missing}", Map.of()));

        assertThat(thrown)
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("missing");
        assertThat(((ValidationException) thrown).getCode())
                .isEqualTo("TEMPLATE_VARIABLE_UNKNOWN");
    }

    @Test
    void reportsEveryUnknownPlaceholder() {
        assertThatThrownBy(() -> renderer.render("${one} and ${two}", Map.of("other", "x")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("one")
                .hasMessageContaining("two");
    }

    @Test
    void doesNotInterpretReplacementSyntaxInValues() {
        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("amount", "a$1\\b");

        String rendered = renderer.render("Amount: ${amount}", variables);

        assertThat(rendered).isEqualTo("Amount: a$1\\b");
    }
}