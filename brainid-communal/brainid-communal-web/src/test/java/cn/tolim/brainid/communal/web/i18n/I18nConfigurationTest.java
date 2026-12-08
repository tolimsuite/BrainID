package cn.tolim.brainid.communal.web.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.LocaleResolver;

class I18nConfigurationTest {

    private final I18nConfiguration configuration = new I18nConfiguration();

    private final MessageSource messageSource = configuration.messageSource();

    private final LocaleResolver localeResolver = configuration.localeResolver();

    @Test
    void resolvesEnglishBaselineFromDefaultBundle() {
        assertThat(messageSource.getMessage("error.invalid_request", null, Locale.ENGLISH))
                .isEqualTo("The request is invalid.");
    }

    @Test
    void resolvesSimplifiedChineseBundle() {
        assertThat(messageSource.getMessage("error.invalid_request", null, Locale.SIMPLIFIED_CHINESE))
                .isEqualTo("\u8bf7\u6c42\u65e0\u6548\u3002");
        assertThat(messageSource.getMessage("error.internal_error", null, Locale.SIMPLIFIED_CHINESE))
                .isEqualTo("\u53d1\u751f\u4e86\u610f\u5916\u9519\u8bef\u3002");
    }

    @Test
    void returnsTheCodeWhenNoMessageExists() {
        assertThat(messageSource.getMessage("missing.key", null, Locale.ENGLISH)).isEqualTo("missing.key");
        assertThat(messageSource.getMessage("missing.key", null, Locale.SIMPLIFIED_CHINESE)).isEqualTo("missing.key");
    }

    @Test
    void resolvesSimplifiedChineseFromAcceptLanguageHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.ACCEPT_LANGUAGE, "zh-CN,zh;q=0.9");

        assertThat(localeResolver.resolveLocale(request)).isEqualTo(Locale.SIMPLIFIED_CHINESE);
    }

    @Test
    void resolvesEnglishFromLanguageRange() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.ACCEPT_LANGUAGE, "en-US,en;q=0.9");

        assertThat(localeResolver.resolveLocale(request)).isEqualTo(Locale.ENGLISH);
    }

    @Test
    void fallsBackToDefaultLocaleForUnsupportedLanguage() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.ACCEPT_LANGUAGE, "fr-FR");

        assertThat(localeResolver.resolveLocale(request)).isEqualTo(Locale.ENGLISH);
    }

    @Test
    void fallsBackToDefaultLocaleWithoutAcceptLanguageHeader() {
        assertThat(localeResolver.resolveLocale(new MockHttpServletRequest())).isEqualTo(Locale.ENGLISH);
    }
}