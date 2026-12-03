package cn.tolim.brainid.communal.core.util.text;

import cn.tolim.brainid.communal.core.util.bean.BeanUtil;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class StrUtils {

    private static final Logger _logger = LoggerFactory.getLogger(StrUtils.class);

    public static ArrayList<String> sqlInjection = null;

    static {
        sqlInjection = new ArrayList<>();
        sqlInjection.add("--");
        sqlInjection.add(";");
        sqlInjection.add("/");
        sqlInjection.add("\\");
        sqlInjection.add("#");
        sqlInjection.add("drop");
        sqlInjection.add("create");
        sqlInjection.add("delete");
        sqlInjection.add("alter");
        sqlInjection.add("truncate");
        sqlInjection.add("update");
        sqlInjection.add("insert");
        sqlInjection.add("union");
        sqlInjection.add("sleep");
        sqlInjection.add("and");
        sqlInjection.add("or");
    }

    public static String limitLength(String strValue, int bytelen) {

        int strlen = bytelen / 3;
        int real_bytelen = strlen * 3;

        if (null == strValue || "".equalsIgnoreCase(strValue)) {
            return "";
        }

        try {
            byte[] utf8_bytes = strValue.getBytes("UTF-8");
            if (utf8_bytes.length <= bytelen) {
                return strValue;
            }
            byte[] cutoff_bytes = new byte[real_bytelen];
            System.arraycopy(utf8_bytes, 0, cutoff_bytes, 0, real_bytelen);

            String strResult = new String(cutoff_bytes, "UTF-8");

            return strResult;

        } catch (Exception e) {
            if (strValue.length() < strlen) {
                return strValue;
            }
            return strValue.substring(0, strlen);
        }

    }

    public static String urlEncode(String url) {
        String tempstr = URLEncoder.encode(url, StandardCharsets.UTF_8);
        return tempstr.replaceAll("\\+", "%20");
    }

    public static String urlDecode(String url) {
        return URLDecoder.decode(url.replaceAll("%20", "\\+"), StandardCharsets.UTF_8);
    }

    public static Boolean specialWord(String string) {
        String regEx = "[`~!@#$%^&*()+=|{}':;',\\[\\].<>/?~！@#�?…�?&*（）—�?+|{}【�?‘；：�?“�?。，、？]";
        return Pattern.compile(regEx).matcher(string).find();
    }

    public static Boolean startWithUpper(String string) {
        return Pattern.compile("^[A-Z]").matcher(string).find();
    }

    public static Boolean startWithLower(String string) {
        return Pattern.compile("^[a-z]").matcher(string).find();
    }

    public static Boolean startWithNumber(String string) {
        return Pattern.compile("^[0-9]").matcher(string).find();
    }

    public static Boolean containsLower(String string) {
        return Pattern.compile("[a-z]").matcher(string).find();
    }

    public static Boolean containsUpper(String string) {
        return Pattern.compile("[A-Z]").matcher(string).find();
    }

    public static Boolean containsChinese(String string) {
        String regEx = "[\u2E80-\u9FFF]+$";
        return Pattern.compile(regEx).matcher(string).find();
    }

    public static Boolean containsPartOrAll(String string, String string2) {
        if (StringUtils.isNotEmpty(string) && StringUtils.isNotEmpty(string2)) {
            return Pattern.compile("[" + string + "]").matcher(string2).find();
        }
        return false;
    }

    public static boolean containsSpace(String string) {
        return string.lastIndexOf(" ") != -1;
    }

    public static Boolean isNumber(String string) {
        return Pattern.compile("[0-9]").matcher(string).find();
    }

    public static int countUpper(String string) {
        int count = 0;
        for (int i = 0; i < string.toCharArray().length; i++) {
            if (containsUpper(String.valueOf(string.charAt(i)))) {
                count++;
            }
        }
        return count;
    }

    public static int countLower(String string) {
        int count = 0;
        for (int i = 0; i < string.toCharArray().length; i++) {
            if (containsLower(String.valueOf(string.charAt(i)))) {
                count++;
            }
        }
        return count;
    }

    public static int countNumber(String string) {
        int count = 0;
        for (int i = 0; i < string.toCharArray().length; i++) {
            if (isNumber(String.valueOf(string.charAt(i)))) {
                count++;
            }
        }
        return count;
    }

    public static int countSpecialWord(String string) {
        int count = 0;
        for (int i = 0; i < string.toCharArray().length; i++) {
            if (specialWord(String.valueOf(string.charAt(i)))) {
                count++;
            }
        }
        return count;
    }

    public static List<String> string2List(String string, String split) {
        String[] strs = {};
        if (StringUtils.isNotEmpty(string)) {
            strs = string.split(split);
        }
        ArrayList<String> resultList = new ArrayList<String>(0);
        for (int i = 0; i < strs.length; i++) {
            if (StringUtils.isNotEmpty(strs[i])) {
                resultList.add(strs[i]);
            }
        }
        resultList.trimToSize();
        return resultList;
    }

    public static String list2String(List<String> list, String split) {
        String string = "";
        if (CollectionUtils.isEmpty(list)) {
            return string;
        }
        for (int i = 0; i < list.size(); i++) {
            if (StringUtils.isNotEmpty(list.get(i))) {
                string += list.get(i) + split;
            }
        }
        if (string.length() > 0) {
            string = string.substring(0, string.length() - 1);
        }
        return string;
    }

    public static int parse2Integer(String string) {
        Integer value = 0;
        try {
            value = Integer.parseInt(string);
        } catch (Exception e) {
            throw new RuntimeException("parse " + string + " to  Integer error.");
        }
        return value;
    }

    public static Map<String, List<String>> processStr(String proValue, String key, String value) {
        Map<String, List<String>> map = new HashMap<String, List<String>>();
        List<String> idList = new ArrayList<String>();
        List<String> nameList = new ArrayList<String>();
        if (StringUtils.isNotEmpty(proValue)) {
            List<String> list = StrUtils.string2List(proValue, ",");
            for (String str : list) {
                idList.add(str.split("\\,")[0]);
                nameList.add(str.split("\\,")[1]);
            }
        }
        map.put(key, idList);
        map.put(value, nameList);
        return map;
    }

    @SuppressWarnings("rawtypes")
    public static String convertPropVal(List list, String propName, String split) {
        String retVal = "";
        for (Object obj : list) {
            if (StringUtils.isNotEmpty(retVal)) {
                retVal += split;
            }
            retVal += BeanUtil.getValue(obj, propName);
        }
        return retVal;
    }

    @SuppressWarnings("rawtypes")
    public static List<String> convertList(List list, String propName) {
        List<String> strList = new ArrayList<String>();
        for (Object obj : list) {
            strList.add(BeanUtil.getValue(obj, propName));
        }
        return strList;
    }

    @SuppressWarnings("rawtypes")
    public static Map<String, List<String>> convertListToMap(List list, String... propNames) {
        Map<String, List<String>> map = new HashMap<String, List<String>>();
        for (String name : propNames) {
            List<String> strList = new ArrayList<String>();
            for (Object obj : list) {
                strList.add(BeanUtil.getValue(obj, name));
            }
            map.put(name, strList);
        }
        return map;
    }

    public static String convertWeekStr(String str, String split) {
        String retVal = "";
        try {
            if (StringUtils.isNotEmpty(str)) {
                String[] array = str.split("\\" + split);
                for (int i = 0; i < array.length; i++) {
                    if (StringUtils.isNotEmpty(retVal)) {
                        retVal += split;
                    }
                    retVal += (Integer.parseInt(array[i]) + 1);
                }
            }
        } catch (NumberFormatException e) {
            _logger.error("Failed to convert week value '{}'", str, e);
            throw new IllegalArgumentException("Failed to convert week value '" + str + "'", e);
        }
        return retVal;
    }

    public static List<String> convertToSingleList(List<String> list) {
        return convertToSingleList(list, ",");
    }

    public static List<String> convertToSingleList(List<String> list, String reg) {
        List<String> result = new ArrayList<String>();
        if (list != null && list.size() > 0) {
            for (String str : list) {
                String[] arrStr = str.split(reg);
                for (int i = 0; i < arrStr.length; i++) {
                    result.add(arrStr[i]);
                }
            }
        }
        return result;
    }

    public static Map<String, String> aduserName2Map(String activeDirectoryUserName) {
        if (StringUtils.isEmpty(activeDirectoryUserName)) {
            return null;
        }
        Map<String, String> map = new HashMap<String, String>();
        int index = 0;
        if ((index = activeDirectoryUserName.indexOf("\\")) > 0) {
            map.put("domain", activeDirectoryUserName.substring(0, index));
            map.put("userName", activeDirectoryUserName.substring(index + 1, activeDirectoryUserName.length()));
        } else if ((index = activeDirectoryUserName.indexOf("@")) > 0) {
            map.put("userName", activeDirectoryUserName.substring(0, index));
            map.put("domain", activeDirectoryUserName.substring(index + 1));
        } else {
            map.put("userName", activeDirectoryUserName);
        }
        return map;
    }

    public static String takeoffDomain(String activeDirectoryUserName) {
        Map<String, String> map = aduserName2Map(activeDirectoryUserName);
        if (BeanUtil.isNotNull(map)) {
            return map.get("userName");
        }
        return null;
    }

    public static String getActiveDirectoryDomin(String activeDirectoryUserName) {
        Map<String, String> map = aduserName2Map(activeDirectoryUserName);
        if (BeanUtil.isNotNull(map)) {
            return map.get("domain");
        }
        return null;
    }

    public static boolean isValidEmail(String email) {
        String reg = "\\w+@(\\w+\\.){1,3}\\w+";
        Pattern pattern = Pattern.compile(reg);
        boolean flag = false;
        if (email != null) {
            Matcher matcher = pattern.matcher(email);
            flag = matcher.matches();
        }
        return flag;
    }

    public static boolean isValidMobileNo(String mobileNo) {
        boolean flag = false;
        Pattern p = Pattern.compile("^((13[0-9])|(14[0-9])|(15[0-9])|(16[0-9])|(17[0-9])|(18[0-9])|(19[0-9]))\\d{8}$");
        Matcher match = p.matcher(mobileNo);
        if (mobileNo != null) {
            flag = match.matches();
        }
        return flag;
    }

    public static boolean filtersSQLInjection(String filters) {
        for (String s : sqlInjection) {
            if (filters.indexOf(s) > -1) {
                return true;
            }
        }
        return false;
    }

}
