package cn.tolim.brainid.core.security.configurer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.setting.SecuritySettingConstants;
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

  @Test
  void resolvesSessionValidTimeWithDefaultAndFallback() {
    SettingRepository repository = mock(SettingRepository.class);

    assertThat(DefaultSecurityConfigurers.resolveSessionValidTime(repository))
        .isEqualTo(18000);

    when(repository.findByName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME))
        .thenReturn(
            new SettingEntity()
                .setName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME)
                .setValue("3600"));
    assertThat(DefaultSecurityConfigurers.resolveSessionValidTime(repository)).isEqualTo(3600);

    when(repository.findByName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME))
        .thenReturn(
            new SettingEntity()
                .setName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME)
                .setValue("invalid"));
    assertThat(DefaultSecurityConfigurers.resolveSessionValidTime(repository))
        .isEqualTo(18000);

    when(repository.findByName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME))
        .thenReturn(
            new SettingEntity()
                .setName(SecuritySettingConstants.SECURITY_BASIC_SESSION_VALID_TIME)
                .setValue("100"));
    assertThat(DefaultSecurityConfigurers.resolveSessionValidTime(repository))
        .isEqualTo(18000);
  }
}
