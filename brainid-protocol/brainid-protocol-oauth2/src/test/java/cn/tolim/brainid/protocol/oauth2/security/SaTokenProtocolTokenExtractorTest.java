package cn.tolim.brainid.protocol.oauth2.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class SaTokenProtocolTokenExtractorTest {

    @Test
    void readsTheTokenFromACookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("satoken", "cookie-token"));

        assertThat(extractor(SaTokenSettings.defaults()).extract(request)).isEqualTo("cookie-token");
    }

    @Test
    void readsTheTokenFromAHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("satoken", "header-token");

        assertThat(extractor(SaTokenSettings.defaults()).extract(request)).isEqualTo("header-token");
    }

    @Test
    void readsTheTokenFromARequestParameter() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("satoken", "parameter-token");

        assertThat(extractor(SaTokenSettings.defaults()).extract(request)).isEqualTo("parameter-token");
    }

    @Test
    void prefersTheRequestParameterOverTheHeaderAndCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("satoken", "parameter-token");
        request.addHeader("satoken", "header-token");
        request.setCookies(new Cookie("satoken", "cookie-token"));

        assertThat(extractor(SaTokenSettings.defaults()).extract(request)).isEqualTo("parameter-token");
    }

    @Test
    void honorsTheConfiguredTokenName() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(
                new Cookie("brainid.session-token", "cookie-token"),
                new Cookie("satoken", "wrong-token"));

        SaTokenSettings settings = new SaTokenSettings("brainid.session-token", true, true, true, "");
        assertThat(extractor(settings).extract(request)).isEqualTo("cookie-token");
    }

    @Test
    void stripsTheConfiguredTokenPrefix() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("satoken", "Bearer abc");

        SaTokenSettings settings = new SaTokenSettings("satoken", true, true, true, "Bearer");
        assertThat(extractor(settings).extract(request)).isEqualTo("abc");
    }

    @Test
    void rejectsATokenWithoutTheConfiguredPrefix() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("satoken", "abc");

        SaTokenSettings settings = new SaTokenSettings("satoken", true, true, true, "Bearer");
        assertThat(extractor(settings).extract(request)).isNull();
    }

    @Test
    void ignoresDisabledSources() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("satoken", "header-token");
        request.setCookies(new Cookie("satoken", "cookie-token"));

        SaTokenSettings settings = new SaTokenSettings("satoken", false, false, false, "");
        assertThat(extractor(settings).extract(request)).isNull();
    }

    @Test
    void returnsNullWithoutAToken() {
        assertThat(extractor(SaTokenSettings.defaults()).extract(new MockHttpServletRequest())).isNull();
    }

    private static SaTokenProtocolTokenExtractor extractor(SaTokenSettings settings) {
        return new SaTokenProtocolTokenExtractor(settings);
    }
}