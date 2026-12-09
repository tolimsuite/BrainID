package cn.tolim.brainid.communal.jackjson.encrypt;

import static cn.tolim.brainid.communal.constant.SettingConstants.AES_SECRET;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.util.AesUtils;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.util.Assert;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class EncryptContextHelp {
  public static String encrypt(String content) {
    return AesUtils.encrypt(content, getAesSecret());
  }

  public static String decrypt(String content) {
    if (Objects.isNull(content)) {
      return null;
    }
    return AesUtils.decrypt(content, getAesSecret());
  }

  public static String getAesSecret() {
    SettingEntity setting = getSettingRepository().findByName(AES_SECRET);
    Assert.notNull(setting, "aes secret must not be null");
    return setting.getValue();
  }

  private static SettingRepository getSettingRepository() {
    return ApplicationContextHelp.getBean(SettingRepository.class);
  }
}
