package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.i18n.Messages;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;
import net.sourceforge.pinyin4j.format.exception.BadHanyuPinyinOutputFormatCombination;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Pinyin4jUtils {

  private static final Logger LOGGER = LoggerFactory.getLogger(Pinyin4jUtils.class);

  public static String getFirstSpellPinYin(String src, boolean isFullSpell) {
    String targetStr =
        Pinyin4jUtils.makeStringByStringSet(Pinyin4jUtils.getPinyin(src, isFullSpell));
    String[] split = targetStr.split(",");
    if (split.length > 1) {
      targetStr = split[0];
    }
    return targetStr;
  }

  public static String makeStringByStringSet(Set<String> stringSet) {
    StringBuilder str = new StringBuilder();
    int i = 0;
    if (stringSet.size() > 0) {
      for (String s : stringSet) {
        if (i == stringSet.size() - 1) {
          str.append(s);
        } else {
          str.append(s).append(",");
        }
        i++;
      }
    }
    return str.toString().toLowerCase();
  }

  @SuppressWarnings("AlibabaAvoidComplexCondition")
  public static Set<String> getPinyin(String src, boolean isFullSpell) {
    if (src != null && !"".equalsIgnoreCase(src.trim())) {
      char[] srcChar;
      srcChar = src.toCharArray();

      HanyuPinyinOutputFormat hanYuPinOutputFormat = new HanyuPinyinOutputFormat();

      hanYuPinOutputFormat.setCaseType(HanyuPinyinCaseType.LOWERCASE);
      hanYuPinOutputFormat.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
      hanYuPinOutputFormat.setVCharType(HanyuPinyinVCharType.WITH_V);

      String[][] temp = new String[src.length()][];
      for (int i = 0; i < srcChar.length; i++) {
        char c = srcChar[i];

        if (String.valueOf(c).matches("[\\u4E00-\\u9FA5]+")) {
          try {
            temp[i] = PinyinHelper.toHanyuPinyinStringArray(srcChar[i], hanYuPinOutputFormat);
            if (!isFullSpell) {
              if (i == 0) {
              } else {
                String[] tTemps = new String[temp[i].length];
                for (int j = 0; j < temp[i].length; j++) {
                  char t = temp[i][j].charAt(0);
                  tTemps[j] = Character.toString(t);
                }
                temp[i] = tTemps;
              }
            }
          } catch (BadHanyuPinyinOutputFormatCombination e) {
            LOGGER.warn(Messages.get("log.support.pinyin.convert_failed"), e);
          }
        } else if (((int) c >= 65 && (int) c <= 90) || ((int) c >= 97 && (int) c <= 122)) {
          temp[i] = new String[] {String.valueOf(srcChar[i])};
        } else {
          temp[i] = new String[] {""};
        }
      }
      String[] pingYinArray = exchange(temp);
      return new HashSet<>(Arrays.asList(pingYinArray));
    }
    return null;
  }

  public static String[] exchange(String[][] strJaggedArray) {
    String[][] temp = doExchange(strJaggedArray);
    return temp[0];
  }

  private static String[][] doExchange(String[][] strJaggedArray) {
    int len = strJaggedArray.length;
    if (len >= 2) {
      int len1 = strJaggedArray[0].length;
      int len2 = strJaggedArray[1].length;
      int newLen = len1 * len2;
      String[] temp = new String[newLen];
      int index = 0;
      for (int i = 0; i < len1; i++) {
        for (int j = 0; j < len2; j++) {
          temp[index] = strJaggedArray[0][i] + strJaggedArray[1][j];
          index++;
        }
      }
      String[][] newArray = new String[len - 1][];
      System.arraycopy(strJaggedArray, 2, newArray, 1, len - 2);
      newArray[0] = temp;
      return doExchange(newArray);
    } else {
      return strJaggedArray;
    }
  }

  public static String getPinYinHeadChar(String str) {
    StringBuilder convert = new StringBuilder();
    for (int j = 0; j < str.length(); j++) {
      char word = str.charAt(j);
      String[] pinyinArray = PinyinHelper.toHanyuPinyinStringArray(word);
      if (pinyinArray != null) {
        convert.append(pinyinArray[0].charAt(0));
      } else {
        convert.append(word);
      }
    }
    return convert.toString();
  }
}
