package cn.tolim.brainid.mgt.converter.identitysource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.constant.SettingConstants;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.entity.identitysource.config.JobConfig;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.identitysource.feishu.FeiShuConfig;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceConfigSaveParam;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.util.AesUtils;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

class IdentitySourceConverterTest {

  private final IdentitySourceConverter converter = new IdentitySourceConverter();

  @BeforeEach
  void bindEncryptionSecret() {
    SettingEntity setting = new SettingEntity();
    setting.setValue(AesUtils.generateKey());
    SettingRepository settingRepository = mock(SettingRepository.class);
    when(settingRepository.findByName(SettingConstants.AES_SECRET)).thenReturn(setting);
    ApplicationContext context = mock(ApplicationContext.class);
    when(context.getBean(SettingRepository.class)).thenReturn(settingRepository);
    ApplicationContextHelp.setApplicationContext(context);
  }

  @Test
  void convertsFeishuBasicConfigMapToStoredJson() {
    IdentitySourceConfigSaveParam param = new IdentitySourceConfigSaveParam();
    param.setId("source-1");
    param.setBasicConfig(
        Map.of(
            "appId", "cli_test",
            "appSecret", "secret",
            "encryptKey", "encrypt-key",
            "verificationToken", "token"));
    param.setStrategyConfig(new StrategyConfig());
    param.setJobConfig(new JobConfig());

    IdentitySourceEntity entity =
        converter.saveConfigParamConverterToEntity(param, IdentitySourceProvider.FEISHU);

    assertThat(entity.getBasicConfig()).contains("\"appId\":\"cli_test\"");
    assertThat(entity.getConfigured()).isTrue();
    FeiShuConfig restored = decrypt(entity.getBasicConfig());
    assertThat(restored.getAppId()).isEqualTo("cli_test");
    assertThat(restored.getAppSecret()).isEqualTo("secret");
  }

  private FeiShuConfig decrypt(String stored) {
    try {
      return EncryptionModule.deserializerDecryptWithDefaultTyping()
          .readValue(stored, FeiShuConfig.class);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
