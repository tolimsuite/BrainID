package cn.tolim.brainid.communal.web.xss;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HtmlMetacharacterEscaperTest {

    @Test
    void escapesMarkupMetacharacters() {
        assertThat(HtmlMetacharacterEscaper.escape("<b>\"x\" & 'y'</b>"))
                .isEqualTo("&lt;b&gt;&quot;x&quot; &amp; &#39;y&#39;&lt;/b&gt;");
    }

    @Test
    void leavesPlainTextUnchanged() {
        assertThat(HtmlMetacharacterEscaper.escape("plain text 42")).isEqualTo("plain text 42");
    }

    @Test
    void preservesExistingNamedAndNumericEntities() {
        assertThat(HtmlMetacharacterEscaper.escape("&lt;b&gt; &amp; &#39; &#x27;"))
                .isEqualTo("&lt;b&gt; &amp; &#39; &#x27;");
    }

    @Test
    void escapesAmpersandsThatDoNotFormEntities() {
        assertThat(HtmlMetacharacterEscaper.escape("a & b & c"))
                .isEqualTo("a &amp; b &amp; c");
    }

    @Test
    void preservesEntityShapedReferencesIncludingUnknownNames() {
        assertThat(HtmlMetacharacterEscaper.escape("&broken; &nbsp; &amp;"))
                .isEqualTo("&broken; &nbsp; &amp;");
    }

    @Test
    void isIdempotentForMixedInput() {
        String escaped = HtmlMetacharacterEscaper.escape("<a href=\"x\">&amp; 'quote'</a>");

        assertThat(HtmlMetacharacterEscaper.escape(escaped)).isEqualTo(escaped);
    }
}