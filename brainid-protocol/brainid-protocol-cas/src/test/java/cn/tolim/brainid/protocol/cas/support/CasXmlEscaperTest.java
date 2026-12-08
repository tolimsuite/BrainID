package cn.tolim.brainid.protocol.cas.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CasXmlEscaperTest {

    @Test
    void escapesXmlMetacharacters() {
        assertThat(CasXmlEscaper.escape("a&b<c>d\"e'f")).isEqualTo("a&amp;b&lt;c&gt;d&quot;e&apos;f");
    }

    @Test
    void keepsWhitespaceCharacters() {
        assertThat(CasXmlEscaper.escape("line\nnext\tcell")).isEqualTo("line\nnext\tcell");
    }

    @Test
    void dropsControlCharactersThatXmlForbids() {
        assertThat(CasXmlEscaper.escape("a\u0001b\u001fc")).isEqualTo("abc");
    }
}