package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public class Md5Utils {

  public static String md516(String plainText) {
    return md516(plainText, StandardCharsets.UTF_8.name());
  }

  public static String md516(String plainText, String charSet) {
    return CryptoFacade.md5Hex(plainText.getBytes(Charset.forName(charSet))).substring(8, 24);
  }

  public static String md532(String plainText) {
    return md532(plainText, StandardCharsets.UTF_8.name());
  }

  public static String md532(String plainText, String charSet) {
    return CryptoFacade.md5Hex(plainText.getBytes(Charset.forName(charSet)));
  }

  public static String getMd5Code(String strObj) {
    return CryptoFacade.md5Hex(strObj.getBytes(StandardCharsets.UTF_8));
  }

  public static String encode(String text) {
    return CryptoFacade.md5Hex(text.getBytes(StandardCharsets.UTF_8)).toUpperCase();
  }
}
