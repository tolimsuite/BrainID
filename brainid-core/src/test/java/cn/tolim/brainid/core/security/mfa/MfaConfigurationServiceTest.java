package cn.tolim.brainid.core.security.mfa;

import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_MFA_CONFIG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.support.exception.BrainIdException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MfaConfigurationServiceTest {

  private final SettingRepository settingRepository = mock(SettingRepository.class);
  private final MfaConfigurationService service = new MfaConfigurationService(settingRepository);

  @Test
  void enablesAllSupportedMethodsByDefaultWhenNoSettingExists() {
    when(settingRepository.findByName(SECURITY_MFA_CONFIG)).thenReturn(null);

    assertThat(service.getEnabledMethods())
        .containsExactlyInAnyOrder(MfaMethod.SMS, MfaMethod.EMAIL, MfaMethod.OTP);
  }

  @Test
  void readsTheStoredEnabledMethodsAndTreatsAnEmptySettingAsAllDisabled() {
    SettingEntity setting = new SettingEntity();
    setting.setValue("SMS,OTP");
    when(settingRepository.findByName(SECURITY_MFA_CONFIG)).thenReturn(setting);
    assertThat(service.getEnabledMethods()).containsExactlyInAnyOrder(MfaMethod.SMS, MfaMethod.OTP);

    setting.setValue("");
    assertThat(service.getEnabledMethods()).isEqualTo(Set.of());
  }

  @Test
  void rejectsUnsupportedBiometricMethodsWithoutSaving() {
    assertThatThrownBy(() -> service.saveEnabledMethods(List.of(MfaMethod.FACE)))
        .isInstanceOf(BrainIdException.class)
        .hasMessageContaining("FACE");

    verify(settingRepository, never()).save(any(SettingEntity.class));
  }

  @Test
  void normalizesAndPersistsTheSupportedMethods() {
    when(settingRepository.findByName(SECURITY_MFA_CONFIG)).thenReturn(null);

    service.saveEnabledMethods(List.of(MfaMethod.EMAIL, MfaMethod.SMS, MfaMethod.EMAIL));

    ArgumentCaptor<SettingEntity> captor = ArgumentCaptor.forClass(SettingEntity.class);
    verify(settingRepository).save(captor.capture());
    assertThat(captor.getValue().getName()).isEqualTo(SECURITY_MFA_CONFIG);
    assertThat(captor.getValue().getValue()).isEqualTo("SMS,EMAIL");
  }
}
