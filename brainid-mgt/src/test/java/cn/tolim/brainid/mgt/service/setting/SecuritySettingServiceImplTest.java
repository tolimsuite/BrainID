package cn.tolim.brainid.mgt.service.setting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.converter.setting.SecuritySettingConverter;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityBasicSaveParam;
import cn.tolim.brainid.mgt.service.setting.impl.SecuritySettingServiceImpl;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class SecuritySettingServiceImplTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);

  private final SecuritySettingConverter converter = mock(SecuritySettingConverter.class);

  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);

  private final SecuritySettingServiceImpl service = createService();

  private SecuritySettingServiceImpl createService() {
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getBean(StringRedisTemplate.class))
        .thenReturn(mock(StringRedisTemplate.class));
    ApplicationContextHelp.setApplicationContext(applicationContext);
    AsyncConfigurer asyncConfigurer = mock(AsyncConfigurer.class);
    when(asyncConfigurer.getAsyncExecutor()).thenReturn(Runnable::run);
    when(sessionRegistry.getAllPrincipals()).thenReturn(List.of());
    return new SecuritySettingServiceImpl(
        settingRepository, converter, settingRepository, sessionRegistry, asyncConfigurer);
  }

  @BeforeEach
  void bindSession() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(new MockHttpSession());
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
  }

  @AfterEach
  void unbindSession() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void savesBasicConfigThroughUpsertWithoutSoftDeletingExistingRows() {
    SecurityBasicSaveParam param = new SecurityBasicSaveParam();
    param.setSessionMaximum(2);
    List<SettingEntity> settings =
        List.of(new SettingEntity().setName("security.basic.session_maximum").setValue("2"));
    when(converter.securityBasicSaveParamConvertToEntity(param)).thenReturn(settings);
    when(settingRepository.save(settings)).thenReturn(true);

    assertThat(service.saveBasicConfig(param)).isTrue();

    verify(settingRepository).save(settings);
    verify(settingRepository, never()).deleteByName(anyString());
  }
}
