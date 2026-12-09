package cn.tolim.brainid.communal.constant;

import cn.tolim.brainid.support.constant.BrainIdConstants;

public final class SessionConstants {
  public static final String SESSION_PATH = BrainIdConstants.API_PATH + "/session";

  public static final String CURRENT_USER = SESSION_PATH + "/current_user";

  public static final String CURRENT_STATUS = SESSION_PATH + "/current_status";
}
