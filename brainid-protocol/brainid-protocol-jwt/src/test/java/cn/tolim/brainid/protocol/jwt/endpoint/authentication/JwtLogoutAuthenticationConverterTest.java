package cn.tolim.brainid.protocol.jwt.endpoint.authentication;

import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.POST_LOGOUT_REDIRECT_URI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.protocol.jwt.authentication.JwtLogoutAuthenticationToken;
import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class JwtLogoutAuthenticationConverterTest {

  private final JwtLogoutAuthenticationConverter converter = new JwtLogoutAuthenticationConverter();

  @AfterEach
  void clearContext() {
    ApplicationContextHolder.resetContext();
  }

  @Test
  void convertsLogoutRequest() {
    setApplicationContext();
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/logout");
    request.addParameter(POST_LOGOUT_REDIRECT_URI, "https://app.example.com/logout");

    JwtLogoutAuthenticationToken token = (JwtLogoutAuthenticationToken) converter.convert(request);

    assertThat(token.getPostLogoutRedirectUri()).isEqualTo("https://app.example.com/logout");
    assertThat(token.getConfig().getAppCode()).isEqualTo("app-code");
  }

  @Test
  void rejectsMissingPostLogoutRedirectUri() {
    setApplicationContext();

    assertThatThrownBy(() -> converter.convert(new MockHttpServletRequest("GET", "/logout")))
        .isInstanceOf(JwtAuthenticationException.class);
  }

  private void setApplicationContext() {
    JwtProtocolConfig config =
        JwtProtocolConfig.builder()
            .appId("app-id")
            .appName("App")
            .clientId("client-id")
            .clientSecret("client-secret")
            .appCode("app-code")
            .appTemplate("jwt")
            .postLogoutRedirectUri("https://app.example.com/logout")
            .build();
    ApplicationContext applicationContext =
        new ApplicationContext() {
          @Override
          public String getAppId() {
            return config.getAppId();
          }

          @Override
          public String getClientId() {
            return config.getClientId();
          }

          @Override
          public String getAppCode() {
            return config.getAppCode();
          }

          @Override
          public String getAppTemplate() {
            return config.getAppTemplate();
          }

          @Override
          public Map<String, Object> getConfig() {
            return Map.of(JwtProtocolConfig.class.getName(), config);
          }
        };
    ApplicationContextHolder.setContext(applicationContext);
  }
}
