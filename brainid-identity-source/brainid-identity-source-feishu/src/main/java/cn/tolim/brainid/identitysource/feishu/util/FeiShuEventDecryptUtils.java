package cn.tolim.brainid.identitysource.feishu.util;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import java.security.GeneralSecurityException;

public final class FeiShuEventDecryptUtils {

  private FeiShuEventDecryptUtils() {}

  public static String decrypt(String key, String payload) {
    try {
      return CryptoFacade.aesCbcDecrypt(payload, key);
    } catch (GeneralSecurityException e) {
      throw new BrainIdException(
          Messages.get("error.identity_source.feishu.decrypt_failed"), e);
    }
  }
}
