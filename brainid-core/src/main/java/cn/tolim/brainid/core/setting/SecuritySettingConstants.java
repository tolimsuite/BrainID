package cn.tolim.brainid.core.setting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SecuritySettingConstants {

  public static final String SECURITY_PREFIX = "security.";

  public static final String SECURITY_BASIC_PREFIX = SECURITY_PREFIX + "basic.";

  public static final String SECURITY_BASIC_SESSION_VALID_TIME =
      SECURITY_BASIC_PREFIX + "session_valid_time";

  public static final int SECURITY_BASIC_SESSION_VALID_TIME_MIN = 300;

  public static final int SECURITY_BASIC_SESSION_VALID_TIME_MAX = 604800;

  public static final String SECURITY_SESSION_MAXIMUM = SECURITY_BASIC_PREFIX + "session_maximum";

  public static final String VERIFY_CODE_VALID_TIME =
      SECURITY_BASIC_PREFIX + "verify_code_valid_time";

  public static final String SECURITY_BASIC_REMEMBER_ME_VALID_TIME =
      SECURITY_BASIC_PREFIX + "remember_me_valid_time";

  public static final String SECURITY_MFA_CONFIG = SECURITY_PREFIX + "mfa";

  public static final String SECURITY_DEFENSE_POLICY_PREFIX = SECURITY_PREFIX + "defense_strategy.";

  public static final String SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY =
      SECURITY_DEFENSE_POLICY_PREFIX + "content";

  public static final String SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION =
      SECURITY_DEFENSE_POLICY_PREFIX + "login_failure_duration";

  public static final String SECURITY_DEFENSE_POLICY_FAILURE_COUNT =
      SECURITY_DEFENSE_POLICY_PREFIX + "login_failure_count";

  public static final String SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME =
      SECURITY_DEFENSE_POLICY_PREFIX + "auto_unlock_time";

  public static final Map<String, String> SECURITY_BASIC_DEFAULT_SETTINGS = new HashMap<>(16);

  static {
    SECURITY_BASIC_DEFAULT_SETTINGS.put(SECURITY_BASIC_SESSION_VALID_TIME, "18000");

    SECURITY_BASIC_DEFAULT_SETTINGS.put(SECURITY_SESSION_MAXIMUM, "-1");

    SECURITY_BASIC_DEFAULT_SETTINGS.put(VERIFY_CODE_VALID_TIME, "5");

    SECURITY_BASIC_DEFAULT_SETTINGS.put(SECURITY_BASIC_REMEMBER_ME_VALID_TIME, "604800");
  }

  public static final List<String> SECURITY_BASIC_KEY = new ArrayList<>();

  static {
    SECURITY_BASIC_KEY.add(SECURITY_BASIC_SESSION_VALID_TIME);

    SECURITY_BASIC_KEY.add(SECURITY_SESSION_MAXIMUM);

    SECURITY_BASIC_KEY.add(SECURITY_BASIC_REMEMBER_ME_VALID_TIME);

    SECURITY_BASIC_KEY.add(VERIFY_CODE_VALID_TIME);
  }

  public static final List<String> SECURITY_DEFENSE_POLICY_KEY = new ArrayList<>();

  static {
    SECURITY_DEFENSE_POLICY_KEY.add(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY);

    SECURITY_DEFENSE_POLICY_KEY.add(SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION);

    SECURITY_DEFENSE_POLICY_KEY.add(SECURITY_DEFENSE_POLICY_FAILURE_COUNT);

    SECURITY_DEFENSE_POLICY_KEY.add(SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME);
  }

  public static final Map<String, String> SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS =
      new HashMap<>(16);

  static {
    SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.put(
        SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY,
        "default-src 'self' data:; frame-src 'self' login.dingtalk.com"
            + " passport.feishu.cn data:; frame-ancestors 'self' data:;"
            + " script-src 'self' 'unsafe-inline' 'unsafe-eval' https://storage.googleapis.com"
            + " sf3-cn.feishucdn.com;style-src 'self' https://fonts.googleapis.com"
            + " https://cdn.jsdelivr.net 'unsafe-inline'; img-src 'self' https://img.alicdn.com"
            + " https://static-legacy.dingtalk.com  https://joeschmoe.io"
            + " https://api.multiavatar.com blob: data:; font-src 'self' https://fonts.gstatic.com"
            + " data:; worker-src 'self' https://storage.googleapis.com blob:; ");

    SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.put(
        SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION, "5");

    SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.put(SECURITY_DEFENSE_POLICY_FAILURE_COUNT, "3");

    SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.put(SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME, "3");
  }
}
