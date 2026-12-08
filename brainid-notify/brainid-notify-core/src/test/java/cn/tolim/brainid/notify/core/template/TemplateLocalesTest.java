package cn.tolim.brainid.notify.core.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Locale;

import org.junit.jupiter.api.Test;

class TemplateLocalesTest {

    @Test
    void returnsDefaultTagOnlyForRootLocale() {
        assertThat(TemplateLocales.lookupTags(Locale.ROOT)).containsExactly("und");
    }

    @Test
    void returnsLanguageThenDefaultTagForLanguageOnlyLocale() {
        assertThat(TemplateLocales.lookupTags(Locale.ENGLISH)).containsExactly("en", "und");
    }

    @Test
    void returnsExactThenLanguageThenDefaultTagForRegionalLocale() {
        assertThat(TemplateLocales.lookupTags(Locale.forLanguageTag("zh-Hant-TW")))
                .containsExactly("zh-Hant-TW", "zh", "und");
    }

    @Test
    void returnsExactLanguageTagWhenScriptDiffersFromLanguage() {
        assertThat(TemplateLocales.lookupTags(Locale.forLanguageTag("sr-Latn")))
                .containsExactly("sr-Latn", "sr", "und");
    }

    @Test
    void rejectsNullLocale() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TemplateLocales.lookupTags(null))
                .withMessage("locale must not be null");
    }
}