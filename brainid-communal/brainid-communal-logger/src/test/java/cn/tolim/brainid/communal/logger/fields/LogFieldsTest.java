package cn.tolim.brainid.communal.logger.fields;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class LogFieldsTest {

    @Test
    void rendersKeyValuePairsInOrder() {
        String text = LogFields.of()
                .with("operation", "login")
                .with("outcome", "success")
                .text();

        assertThat(text).isEqualTo("operation=login outcome=success");
    }

    @Test
    void rendersNullValues() {
        assertThat(LogFields.of().with("reason", null).text()).isEqualTo("reason=null");
    }

    @Test
    void quotesValuesWithWhitespace() {
        assertThat(LogFields.of().with("target", "user one").text()).isEqualTo("target=\"user one\"");
    }

    @Test
    void escapesQuotesAndBackslashes() {
        assertThat(LogFields.of().with("target", "say \"hi\"\\now").text())
                .isEqualTo("target=\"say \\\"hi\\\"\\\\now\"");
    }

    @Test
    void quotesValuesContainingQuotesOrBackslashesWithoutWhitespace() {
        assertThat(LogFields.of().with("target", "a\"b").text()).isEqualTo("target=\"a\\\"b\"");
        assertThat(LogFields.of().with("target", "a\\b").text()).isEqualTo("target=\"a\\\\b\"");
    }

    @Test
    void escapesLineBreaksAndTabs() {
        assertThat(LogFields.of().with("detail", "first line\nsecond\tline").text())
                .isEqualTo("detail=\"first line\\nsecond\\tline\"");
        assertThat(LogFields.of().with("detail", "carriage\rreturn").text())
                .isEqualTo("detail=\"carriage\\rreturn\"");
    }

    @Test
    void escapesOtherControlCharactersAsUnicode() {
        assertThat(LogFields.of().with("detail", "bell\u0007").text())
                .isEqualTo("detail=\"bell\\u0007\"");
        assertThat(LogFields.of().with("detail", "delete\u007f").text())
                .isEqualTo("detail=\"delete\\u007f\"");
    }

    @Test
    void quotesNonBreakingSpace() {
        assertThat(LogFields.of().with("target", "a\u00a0b").text()).isEqualTo("target=\"a\u00a0b\"");
    }

    @Test
    void keepsPrintableNonAsciiValuesUnquoted() {
        assertThat(LogFields.of().with("target", "用户一").text()).isEqualTo("target=用户一");
    }

    @Test
    void keepsValuesWithoutSpecialCharactersUnquoted() {
        assertThat(LogFields.of().with("target", "a=b,c;d").text()).isEqualTo("target=a=b,c;d");
    }

    @Test
    void rendersEmptyValueAsEmpty() {
        assertThat(LogFields.of().with("reason", "").text()).isEqualTo("reason=");
    }

    @Test
    void rendersLongValuesWithoutTruncation() {
        String longValue = "x".repeat(10_000);

        assertThat(LogFields.of().with("target", longValue).text()).isEqualTo("target=" + longValue);
    }

    @Test
    void repeatedKeyKeepsFirstPositionAndLastValue() {
        String text = LogFields.of()
                .with("operation", "login")
                .with("outcome", "pending")
                .with("operation", "logout")
                .text();

        assertThat(text).isEqualTo("operation=logout outcome=pending");
    }

    @Test
    void rendersEmptyTextWhenNoFields() {
        assertThat(LogFields.of().text()).isEmpty();
    }

    @Test
    void rendersSameTextOnRepeatedCalls() {
        LogFields fields = LogFields.of().with("operation", "login");

        assertThat(fields.text()).isEqualTo("operation=login");
        assertThat(fields.text()).isEqualTo("operation=login");
    }

    @Test
    void acceptsLetterDigitUnderscoreKeys() {
        assertThat(LogFields.of().with("a1_b2", "x").text()).isEqualTo("a1_b2=x");
    }

    @Test
    void rejectsInvalidKeys() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LogFields.of().with("1abc", "x"))
                .withMessageStartingWith("field key must start with a letter");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LogFields.of().with("bad key", "x"))
                .withMessageStartingWith("field key must start with a letter");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LogFields.of().with("a-b", "x"))
                .withMessageStartingWith("field key must start with a letter");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LogFields.of().with("", "x"))
                .withMessageStartingWith("field key must start with a letter");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LogFields.of().with(null, "x"))
                .withMessageStartingWith("field key must start with a letter");
    }
}