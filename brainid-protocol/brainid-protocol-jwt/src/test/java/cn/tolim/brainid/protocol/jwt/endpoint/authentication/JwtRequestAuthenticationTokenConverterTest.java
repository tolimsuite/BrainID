package cn.tolim.brainid.protocol.jwt.endpoint.authentication;

import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.TARGET_URL;
import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.protocol.jwt.authentication.JwtLoginAuthenticationToken;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtRequestAuthenticationTokenConverterTest {

  private final JwtRequestAuthenticationTokenConverter converter =
      new JwtRequestAuthenticationTokenConverter();

  @AfterEach
  void clearContext() {
    ApplicationContextHolder.resetContext();
    SecurityContextHolder.clearContext();
  }

  @Test
  void convertsLoginRequest() {
    JwtProtocolConfig config = config();
    ApplicationContextHolder.setContext(new TestApplicationContext(config));
    TestingAuthenticationToken principal = new TestingAuthenticationToken("user", "credentials");
    SecurityContextHolder.getContext().setAuthentication(principal);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/authorize");
    request.addParameter(TARGET_URL, "https://app.example.com/target");

    JwtLoginAuthenticationToken token = (JwtLoginAuthenticationToken) converter.convert(request);

    assertThat(token.getPrincipal()).isSameAs(principal);
    assertThat(token.getTargetUrl()).isEqualTo("https://app.example.com/target");
    assertThat(token.getConfig()).isSameAs(config);
  }

  private JwtProtocolConfig config() {
    return JwtProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("jwt")
        .build();
  }

  private record TestApplicationContext(JwtProtocolConfig config) implements ApplicationContext {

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
  }
}
