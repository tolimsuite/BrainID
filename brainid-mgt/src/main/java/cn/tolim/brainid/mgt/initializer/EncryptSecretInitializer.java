package cn.tolim.brainid.mgt.initializer;

import static cn.tolim.brainid.communal.constant.SettingConstants.AES_SECRET;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.support.util.AesUtils;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class EncryptSecretInitializer extends AbstractSystemInitializer {

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void init() throws InitializationException {
    SettingEntity optional = settingRepository.findByName(AES_SECRET);
    if (Objects.isNull(optional)) {
      SettingEntity setting = new SettingEntity();
      setting.setName(AES_SECRET);
      setting.setValue(AesUtils.generateKey());
      setting.setDesc("Project aes secret");
      setting.setRemark("This aes secret is automatically created during system initialization.");
      settingRepository.save(setting);
    }
  }

  @Override
  public int getOrder() {
    return Integer.MIN_VALUE;
  }

  private final SettingRepository settingRepository;

  public EncryptSecretInitializer(SettingRepository settingRepository) {
    this.settingRepository = settingRepository;
  }
}
