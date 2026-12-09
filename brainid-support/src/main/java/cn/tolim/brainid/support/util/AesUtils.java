package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import lombok.SneakyThrows;
import org.springframework.util.StringUtils;

public class AesUtils {

  @SneakyThrows
  public static String generateKey() {
    return CryptoFacade.generateAesKey();
  }

  @SneakyThrows
  public static String encrypt(String content, String secretKey) {
    if (!StringUtils.hasText(content)) {
      return null;
    }
    return CryptoFacade.aesGcmEncrypt(content, secretKey);
  }

  @SneakyThrows
  public static String decrypt(String content, String secretKey) {
    if (!StringUtils.hasText(content)) {
      return null;
    }
    return CryptoFacade.aesGcmDecrypt(content, secretKey);
  }
}
