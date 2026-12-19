package cn.tolim.brainid.mgt.service.app.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.exception.app.AppAccountExistException;
import cn.tolim.brainid.communal.exception.app.AppDefaultAccountExistException;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.mgt.converter.app.AppAccountConverter;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccountCreateParam;
import java.util.List;
import org.junit.jupiter.api.Test;

class AppAccountServiceImplTest {

  private final AppAccountConverter converter = mock(AppAccountConverter.class);
  private final AppAccountRepository appAccountRepository = mock(AppAccountRepository.class);
  private final AppRepository appRepository = mock(AppRepository.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final AppAccountServiceImpl service =
      new AppAccountServiceImpl(converter, appAccountRepository, appRepository, userRepository);

  @Test
  void duplicateAccountCheckUsesTheTargetUserIdFromTheRequest() {
    AppAccountCreateParam param = param();
    AppAccountEntity existing = new AppAccountEntity();
    existing.setAccount("alice");
    when(appAccountRepository.findByAppIdAndUserId("app-1", "target-user"))
        .thenReturn(List.of(existing));

    assertThatThrownBy(() -> service.createAppAccount(param))
        .isInstanceOf(AppAccountExistException.class);
    verify(appAccountRepository, never()).save(any());
  }

  @Test
  void defaultAccountCheckUsesTheTargetUserIdFromTheRequest() {
    AppAccountCreateParam param = param();
    param.setDefaulted(true);
    AppAccountEntity existing = new AppAccountEntity();
    existing.setAccount("another");
    existing.setDefaulted(true);
    when(appAccountRepository.findByAppIdAndUserId("app-1", "target-user"))
        .thenReturn(List.of(existing));

    assertThatThrownBy(() -> service.createAppAccount(param))
        .isInstanceOf(AppDefaultAccountExistException.class);
    verify(appAccountRepository, never()).save(any());
  }

  @Test
  void createsTheAccountForTheTargetUserId() {
    AppAccountCreateParam param = param();
    AppAccountEntity entity = new AppAccountEntity();
    entity.setAppId("app-1");
    entity.setUserId("target-user");
    entity.setAccount("alice");
    when(appAccountRepository.findByAppIdAndUserId("app-1", "target-user"))
        .thenReturn(List.of());
    when(converter.appAccountCreateParamConvertToEntity(param)).thenReturn(entity);

    service.createAppAccount(param);

    verify(appAccountRepository).findByAppIdAndUserId("app-1", "target-user");
    verify(appAccountRepository).save(entity);
  }

  private AppAccountCreateParam param() {
    AppAccountCreateParam param = new AppAccountCreateParam();
    param.setAppId("app-1");
    param.setUserId("target-user");
    param.setAccount("alice");
    param.setDefaulted(false);
    return param;
  }
}
