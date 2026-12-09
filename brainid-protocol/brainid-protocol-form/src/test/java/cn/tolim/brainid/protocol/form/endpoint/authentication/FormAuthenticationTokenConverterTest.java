package cn.tolim.brainid.protocol.form.endpoint.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.protocol.form.authentication.FormRequestAuthenticationToken;
import cn.tolim.brainid.protocol.form.exception.FormAuthenticationException;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

class FormAuthenticationTokenConverterTest {

  private final FormAuthenticationTokenConverter converter = new FormAuthenticationTokenConverter();

  @AfterEach
  void clearContext() {
    ApplicationContextHolder.resetContext();
    SecurityContextHolder.clearContext();
  }

  @Test
  void convertsRequestUsingApplicationContext() {
    FormProtocolConfig config =
        FormProtocolConfig.builder()
            .appId("app-id")
            .appName("App")
            .clientId("client-id")
            .clientSecret("client-secret")
            .appCode("app-code")
            .appTemplate("form")
            .build();
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getConfig())
        .thenReturn(Map.of(FormProtocolConfig.class.getName(), config));
    ApplicationContextHolder.setContext(applicationContext);
    Authentication principal = new TestingAuthenticationToken("user", "credentials");
    SecurityContextHolder.getContext().setAuthentication(principal);

    Authentication result = converter.convert(new MockHttpServletRequest("GET", "/authorize"));

    assertThat(result).isInstanceOf(FormRequestAuthenticationToken.class);
    FormRequestAuthenticationToken token = (FormRequestAuthenticationToken) result;
    assertThat(token.getPrincipal()).isSameAs(principal);
    assertThat(token.getConfig()).isSameAs(config);
  }

  @Test
  void rejectsRequestWithoutFormConfiguration() {
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getConfig()).thenReturn(Map.of());
    ApplicationContextHolder.setContext(applicationContext);

    assertThatThrownBy(() -> converter.convert(new MockHttpServletRequest("GET", "/authorize")))
        .isInstanceOf(FormAuthenticationException.class);
  }
}
