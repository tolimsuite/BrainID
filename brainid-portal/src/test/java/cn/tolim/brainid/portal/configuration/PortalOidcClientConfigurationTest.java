package cn.tolim.brainid.portal.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

class PortalOidcClientConfigurationTest {

  @Test
  void usesTheConfiguredPublicBaseUrlForTheRedirectUri() {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setAuthPublicBaseUrl("http://sso.localhost:8080/");
    properties.getServer().setPortalPublicBaseUrl("http://portal.localhost:8080/");

    ClientRegistrationRepository repository =
        new PortalOidcClientConfiguration().clientRegistrationRepository(properties, "secret");

    ClientRegistration registration = repository.findByRegistrationId("portal");
    assertThat(registration.getRedirectUri())
        .isEqualTo("http://portal.localhost:8080/login/oauth2/code/portal");
  }

  @Test
  void rejectsAMissingPublicBaseUrl() {
    SupportProperties properties = new SupportProperties();
    properties.getServer().setAuthPublicBaseUrl("http://sso.localhost:8080");
    properties.getServer().setPortalPublicBaseUrl(" ");

    assertThatThrownBy(
            () ->
                new PortalOidcClientConfiguration()
                    .clientRegistrationRepository(properties, "secret"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("portal");
  }
}
