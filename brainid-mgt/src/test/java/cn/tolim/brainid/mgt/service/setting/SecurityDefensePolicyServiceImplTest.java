package cn.tolim.brainid.mgt.service.setting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.converter.setting.SecurityDefensePolicyConverter;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityDefensePolicyParam;
import cn.tolim.brainid.mgt.service.setting.impl.SecurityDefensePolicyServiceImpl;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;

class SecurityDefensePolicyServiceImplTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);

  private final SecurityDefensePolicyConverter converter =
      mock(SecurityDefensePolicyConverter.class);

  private final SecurityDefensePolicyServiceImpl service = createService();

  private SecurityDefensePolicyServiceImpl createService() {
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getBean(StringRedisTemplate.class))
        .thenReturn(mock(StringRedisTemplate.class));
    ApplicationContextHelp.setApplicationContext(applicationContext);
    return new SecurityDefensePolicyServiceImpl(settingRepository, converter);
  }

  @Test
  void savesDefensePolicyThroughUpsertWithoutSoftDeletingExistingRows() {
    SecurityDefensePolicyParam param = new SecurityDefensePolicyParam();
    param.setContentSecurityPolicy("default-src 'self'");
    List<SettingEntity> settings =
        List.of(
            new SettingEntity()
                .setName("security.defense.content_security_policy")
                .setValue("default-src 'self'"));
    when(converter.securityDefensePolicyParamToEntity(param)).thenReturn(settings);
    when(settingRepository.save(settings)).thenReturn(true);

    assertThat(service.saveSecurityDefensePolicyConfig(param)).isTrue();

    verify(settingRepository).save(settings);
    verify(settingRepository, never()).deleteByName(anyString());
  }
}
