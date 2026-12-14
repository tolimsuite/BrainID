package cn.tolim.brainid.mgt.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

class MgtOidcClientConfigurationTest {

  @Test
  void usesTheConfiguredPublicBaseUrlForTheRedirectUri() {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setAuthPublicBaseUrl("http://sso.localhost:8080/");
    properties.getServer().setMgtPublicBaseUrl("http://mgt.localhost:8080/");

    ClientRegistrationRepository repository =
        new MgtOidcClientConfiguration().clientRegistrationRepository(properties, "secret");

    ClientRegistration registration = repository.findByRegistrationId("mgt");
    assertThat(registration.getRedirectUri())
        .isEqualTo("http://mgt.localhost:8080/login/oauth2/code/mgt");
  }

  @Test
  void rejectsAMissingPublicBaseUrl() {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setAuthPublicBaseUrl("http://sso.localhost:8080");
    properties.getServer().setMgtPublicBaseUrl(" ");

    assertThatThrownBy(
            () -> new MgtOidcClientConfiguration().clientRegistrationRepository(properties, "secret"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("mgt");
  }
}
