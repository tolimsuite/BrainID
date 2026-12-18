package cn.tolim.brainid.core.security.configurer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.core.setting.SecuritySettingConstants;
import cn.tolim.brainid.core.setting.StorageProviderSettingConstants;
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

  @Test
  void addsConfiguredStorageDomainToImageSources() throws Exception {
    StorageConfig.Config storage = new StorageConfig.Config();
    storage.setDomain("https://brainid-cos-1470912044.cos.ap-shanghai.myqcloud.com");
    SettingEntity setting =
        new SettingEntity()
            .setName(StorageProviderSettingConstants.STORAGE_PROVIDER_KEY)
            .setValue(
                EncryptionModule.defaultTypingMapper()
                    .writeValueAsString(StorageConfig.builder().config(storage).build()));
    SettingRepository repository = mock(SettingRepository.class);
    when(repository.findByName(StorageProviderSettingConstants.STORAGE_PROVIDER_KEY))
        .thenReturn(setting);
    DefaultSecurityConfigurers configurers = new DefaultSecurityConfigurers(repository);

    String policy =
        configurers.withStorageImageHost(
            SecuritySettingConstants.SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
                SecuritySettingConstants.SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY));

    assertThat(policy)
        .contains("https://brainid-cos-1470912044.cos.ap-shanghai.myqcloud.com");
    assertThat(policy).contains("https://img.alicdn.com");
  }
}
