package cn.tolim.brainid.communal.constant;

import cn.tolim.brainid.support.constant.BrainIdConstants;

public final class SettingConstants {

  public static final String SETTING_PATH = BrainIdConstants.API_PATH + "/setting";

  public static final String SECURITY_PATH = SETTING_PATH + "/security";

  public static final String SETTING_CACHE_NAME = "setting";

  public static final String ADMIN_CACHE_NAME = "admin";

  public static final String AES_SECRET = "security.aes_secret";
}
