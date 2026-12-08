package cn.tolim.brainid.notify.template.render;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Map;

import org.junit.jupiter.api.Test;

class PlaceholderTemplateRendererTest {

    private final PlaceholderTemplateRenderer renderer = new PlaceholderTemplateRenderer();

    @Test
    void replacesSinglePlaceholder() {
        assertThat(renderer.render("Hello {name}", Map.of("name", "Alice"))).isEqualTo("Hello Alice");
    }

    @Test
    void replacesEveryOccurrenceOfMultiplePlaceholders() {
        String rendered = renderer.render(
                "{user-name} books {user_name} at {user.name}; {user-name} again",
                Map.of("user-name", "Alice", "user_name", "10:30", "user.name", "room 1"));

        assertThat(rendered).isEqualTo("Alice books 10:30 at room 1; Alice again");
    }

    @Test
    void replacesValuesContainingDollarAndBackslashLiterally() {
        String rendered = renderer.render("Total: {amount} for {item}", Map.of("amount", "$100 \\ net", "item", "$1"));

        assertThat(rendered).isEqualTo("Total: $100 \\ net for $1");
    }

    @Test
    void returnsTemplateWithoutPlaceholdersUnchanged() {
        assertThat(renderer.render("No placeholders here", Map.of())).isEqualTo("No placeholders here");
    }

    @Test
    void rejectsUnknownPlaceholder() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> renderer.render("Hello {missing}", Map.of("name", "Alice")))
                .withMessage("unknown template placeholder: missing");
    }

    @Test
    void leavesBracesThatDoNotFormPlaceholdersUnchanged() {
        String template = "Empty {} spaced {bad name} and unclosed {name stay literal";

        assertThat(renderer.render(template, Map.of())).isEqualTo(template);
    }

    @Test
    void rejectsNullTemplate() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> renderer.render(null, Map.of()))
                .withMessage("template must not be null");
    }

    @Test
    void rejectsNullVariables() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> renderer.render("{name}", null))
                .withMessage("variables must not be null");
    }
}