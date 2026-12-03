package cn.tolim.brainid.communal.authentication.social.oauth.enums;

import org.apache.commons.lang3.StringUtils;

import java.util.Locale;

public enum AuthUserGender {

    MALE("1", "男"),
    FEMALE("0", "女"),
    UNKNOWN("-1", "未知");

    private final String code;
    private final String desc;

    AuthUserGender(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static AuthUserGender getRealGender(String originalGender) {
        if (originalGender == null || UNKNOWN.getCode().equals(originalGender)) {
            return UNKNOWN;
        }
        String normalized = originalGender.toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "m", "男", "1", "male" -> MALE;
            default -> FEMALE;
        };
    }

    public static AuthUserGender getWechatRealGender(String originalGender) {
        if (StringUtils.isEmpty(originalGender) || "0".equals(originalGender)) {
            return UNKNOWN;
        }
        return getRealGender(originalGender);
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }
}
