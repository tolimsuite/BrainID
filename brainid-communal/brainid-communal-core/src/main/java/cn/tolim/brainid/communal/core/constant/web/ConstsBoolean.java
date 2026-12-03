package cn.tolim.brainid.communal.core.constant.web;

import org.apache.commons.lang3.StringUtils;

public class ConstsBoolean {

    public static final int FALSE = 0;

    public static final int TRUE = 1;


    public static final String YES = "yes";

    public static final String NO = "no";

    public static final String Y = "y";

    public static final String N = "n";

    private int value = FALSE;

    public ConstsBoolean() {

    }

    public static boolean isTrue(int value) {
        return TRUE == value;
    }

    public static boolean isFalse(int value) {
        return FALSE == value;
    }

    public static boolean isTrue(String value) {
        return StringUtils.isNotBlank(value) && (YES.equalsIgnoreCase(value) || Y.equalsIgnoreCase(value));
    }

    public static boolean isFalse(String value) {
        return !isTrue(value);
    }

    public int getValue() {
        return value;
    }

    public boolean isValue() {
        return TRUE == value;
    }

    public void setValue(int value) {
        this.value = value;
    }


}
