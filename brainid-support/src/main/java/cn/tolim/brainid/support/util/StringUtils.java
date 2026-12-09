package cn.tolim.brainid.support.util;

import java.util.ArrayList;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class StringUtils {

  public static final String SPLIT_DEFAULT = ",";

  public static String byteToHexString(byte[] b) {
    StringBuilder result = new StringBuilder();
    for (byte value : b) {
      String hex = Integer.toHexString(value & 0xFF);
      if (hex.length() == 1) {
        hex = '0' + hex;
      }
      result.append(hex.toUpperCase());
    }
    return result.toString();
  }

  private static byte charToByte(char c) {
    return (byte) "0123456789ABCDEF".indexOf(c);
  }

  public static byte[] hexStringToBytes(String hexString) {
    if (hexString == null || "".equals(hexString)) {
      return null;
    }
    hexString = hexString.toUpperCase();
    int length = hexString.length() / 2;
    char[] hexChars = hexString.toCharArray();
    byte[] d = new byte[length];
    for (int i = 0; i < length; i++) {
      int pos = i * 2;
      d[i] = (byte) (charToByte(hexChars[pos]) << 4 | charToByte(hexChars[pos + 1]));
    }
    return d;
  }

  public static String replaceBlank(String value) {
    return value == null ? null : value.replaceAll("\\s+", "");
  }

  public static Map<Character, Long> statisticsCharCount(String string) {
    return Stream.of(string)
        .flatMap(
            (Function<String, Stream<Character>>)
                s -> {
                  final char[] chars = s.toCharArray();
                  final ArrayList<Character> list = new ArrayList<>();
                  for (char aChar : chars) {
                    list.add(aChar);
                  }
                  return list.stream();
                })
        .collect(Collectors.groupingBy(Character::charValue, Collectors.counting()));
  }
}
