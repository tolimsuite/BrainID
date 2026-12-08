package cn.tolim.brainid.communal.core.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class BearerTokensTest {

    @Test
    void formatsHeader() {
        assertThat(BearerTokens.header("abc123")).isEqualTo("Bearer abc123");
    }

    @Test
    void rejectsBlankToken() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> BearerTokens.header(" "))
                .withMessage("token must not be blank");
    }

    @Test
    void parsesHeader() {
        assertThat(BearerTokens.fromHeader("Bearer abc123")).contains("abc123");
    }

    @Test
    void parsesSchemeCaseInsensitively() {
        assertThat(BearerTokens.fromHeader("bearer abc123")).contains("abc123");
        assertThat(BearerTokens.fromHeader("BEARER abc123")).contains("abc123");
    }

    @Test
    void returnsEmptyForOtherOrMissingTokens() {
        assertThat(BearerTokens.fromHeader(null)).isEmpty();
        assertThat(BearerTokens.fromHeader("Basic abc123")).isEmpty();
        assertThat(BearerTokens.fromHeader("Bearer")).isEmpty();
        assertThat(BearerTokens.fromHeader("Bearer   ")).isEmpty();
    }

    @Test
    void trimsTokenWhenFormatting() {
        assertThat(BearerTokens.header(" abc123 ")).isEqualTo("Bearer abc123");
    }

    @Test
    void rejectsMissingToken() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> BearerTokens.header(null))
                .withMessage("token must not be blank");
    }

    @Test
    void rejectsTokenWithControlCharacters() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> BearerTokens.header("abc\ndef"))
                .withMessage("token must not contain control characters");
    }

    @Test
    void parsesHeaderWithExtraWhitespace() {
        assertThat(BearerTokens.fromHeader("  Bearer   abc123  ")).contains("abc123");
    }

    @Test
    void returnsEmptyForTokenWithControlCharacters() {
        assertThat(BearerTokens.fromHeader("Bearer abc\r\nX-Injected: 1")).isEmpty();
    }
}