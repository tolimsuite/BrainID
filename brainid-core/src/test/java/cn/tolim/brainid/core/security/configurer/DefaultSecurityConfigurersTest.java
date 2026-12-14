package cn.tolim.brainid.core.security.configurer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;

class DefaultSecurityConfigurersTest {

  @Test
  void corsConfigurationAllowsFirstPartyOriginsToUseWriteMethods() {
    CorsConfiguration configuration =
        DefaultSecurityConfigurers.corsConfiguration(List.of("http://sso.localhost:8080"));

    assertThat(configuration.checkOrigin("http://sso.localhost:8080"))
        .isEqualTo("http://sso.localhost:8080");
    assertThat(configuration.checkHttpMethod(HttpMethod.PUT)).contains(HttpMethod.PUT);
    assertThat(configuration.checkHttpMethod(HttpMethod.PATCH)).contains(HttpMethod.PATCH);
    assertThat(configuration.checkHttpMethod(HttpMethod.DELETE)).contains(HttpMethod.DELETE);
  }
}
