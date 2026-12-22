package cn.tolim.brainid.core.security.mfa;

import static cn.tolim.brainid.core.setting.SecuritySettingConstants.SECURITY_MFA_CONFIG;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class MfaConfigurationService {

  public static final List<MfaMethod> SUPPORTED_METHODS = List.of(MfaMethod.SMS, MfaMethod.EMAIL, MfaMethod.OTP);

  private static final Set<MfaMethod> DEFAULT_ENABLED_METHODS =
      EnumSet.copyOf(SUPPORTED_METHODS);

  public Set<MfaMethod> getEnabledMethods() {
    SettingEntity setting = settingRepository.findByName(SECURITY_MFA_CONFIG);
    if (setting == null) {
      return Set.copyOf(DEFAULT_ENABLED_METHODS);
    }
    if (!StringUtils.hasText(setting.getValue())) {
      return Set.of();
    }
    EnumSet<MfaMethod> methods = EnumSet.noneOf(MfaMethod.class);
    Arrays.stream(setting.getValue().split(","))
        .map(String::trim)
        .filter(StringUtils::hasText)
        .map(MfaMethod::valueOf)
        .filter(this::isSupported)
        .forEach(methods::add);
    return Set.copyOf(methods);
  }

  public boolean isSupported(MfaMethod method) {
    return SUPPORTED_METHODS.contains(method);
  }

  @Transactional(rollbackFor = Exception.class)
  public void saveEnabledMethods(Collection<MfaMethod> methods) {
    EnumSet<MfaMethod> normalized = EnumSet.noneOf(MfaMethod.class);
    for (MfaMethod method : methods) {
      if (!isSupported(method)) {
        throw new BrainIdException(
            Messages.get("error.core.mfa.method_not_supported", method.getCode()),
            HttpStatus.BAD_REQUEST);
      }
      normalized.add(method);
    }
    SettingEntity setting = settingRepository.findByName(SECURITY_MFA_CONFIG);
    if (setting == null) {
      setting = new SettingEntity().setName(SECURITY_MFA_CONFIG);
    }
    setting.setValue(String.join(",", normalized.stream().map(MfaMethod::name).toList()));
    settingRepository.save(setting);
  }

  private final SettingRepository settingRepository;

  public MfaConfigurationService(SettingRepository settingRepository) {
    this.settingRepository = settingRepository;
  }
}
