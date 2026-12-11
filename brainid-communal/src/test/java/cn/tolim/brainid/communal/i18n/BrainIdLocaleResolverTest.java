package cn.tolim.brainid.communal.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class BrainIdLocaleResolverTest {

  private final BrainIdLocaleResolver resolver = new BrainIdLocaleResolver();

  @Test
  void resolvesTheLocaleCookie() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setCookies(new Cookie(BrainIdLocaleResolver.LOCALE_COOKIE_NAME, "en-US"));

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.ENGLISH);
  }

  @Test
  void fallsBackToTheAcceptLanguageHeader() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept-Language", "en-GB,en;q=0.9");

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.ENGLISH);
  }

  @Test
  void ignoresUnsupportedLocalesAndDefaultsToSimplifiedChinese() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept-Language", "fr-FR");

    assertThat(resolver.resolveLocale(request)).isEqualTo(Locale.SIMPLIFIED_CHINESE);
  }

  @Test
  void exposesTheRequestLocaleToTheFilterChainAndRestoresIt() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("Accept-Language", "en");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<Locale> observed = new AtomicReference<>();
    FilterChain chain =
        (filterRequest, filterResponse) -> observed.set(LocaleContextHolder.getLocale());

    new BrainIdLocaleContextFilter(resolver).doFilter(request, response, chain);

    assertThat(observed.get()).isEqualTo(Locale.ENGLISH);
    assertThat(LocaleContextHolder.getLocaleContext()).isNull();
  }
}
