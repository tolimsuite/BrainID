package cn.tolim.brainid.uc.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

class UcOidcClientConfigurationTest {

  @Test
  void usesTheConfiguredPublicBaseUrlForTheRedirectUri() {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setAuthPublicBaseUrl("http://sso.localhost:8080/");
    properties.getServer().setUcPublicBaseUrl("http://uc.localhost:8080/");

    ClientRegistrationRepository repository =
        new UcOidcClientConfiguration().clientRegistrationRepository(properties, "secret");

    ClientRegistration registration = repository.findByRegistrationId("uc");
    assertThat(registration.getRedirectUri())
        .isEqualTo("http://uc.localhost:8080/login/oauth2/code/uc");
  }

  @Test
  void rejectsAMissingPublicBaseUrl() {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setAuthPublicBaseUrl("http://sso.localhost:8080");
    properties.getServer().setUcPublicBaseUrl(" ");

    assertThatThrownBy(
            () ->
                new UcOidcClientConfiguration()
                    .clientRegistrationRepository(properties, "secret"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("uc");
  }
}
