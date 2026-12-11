package cn.tolim.brainid.mgt.service.setting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.converter.setting.PasswordPolicyConverter;
import cn.tolim.brainid.mgt.pojo.save.setting.PasswordPolicySaveParam;
import cn.tolim.brainid.mgt.service.setting.impl.PasswordPolicyServiceImpl;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.security.password.weak.PasswordWeakLib;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;

class PasswordPolicyServiceImplTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);

  private final PasswordPolicyConverter converter = mock(PasswordPolicyConverter.class);

  private final PasswordPolicyServiceImpl service = createService();

  private PasswordPolicyServiceImpl createService() {
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getBean(StringRedisTemplate.class))
        .thenReturn(mock(StringRedisTemplate.class));
    ApplicationContextHelp.setApplicationContext(applicationContext);
    return new PasswordPolicyServiceImpl(
        settingRepository, converter, settingRepository, mock(PasswordWeakLib.class));
  }

  @Test
  void savesPasswordPolicyThroughUpsertWithoutSoftDeletingExistingRows() {
    PasswordPolicySaveParam param = new PasswordPolicySaveParam();
    List<SettingEntity> settings =
        List.of(new SettingEntity().setName("password.policy.weak_password_check").setValue("true"));
    when(converter.passwordPolicySaveParamConvertToEntity(param)).thenReturn(settings);
    when(settingRepository.save(settings)).thenReturn(true);

    assertThat(service.savePasswordPolicyConfig(param)).isTrue();

    verify(settingRepository).save(settings);
    verify(settingRepository, never()).deleteByName(anyString());
  }
}
