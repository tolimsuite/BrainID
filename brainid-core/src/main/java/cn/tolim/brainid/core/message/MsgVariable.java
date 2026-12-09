package cn.tolim.brainid.core.message;

import java.io.Serializable;

public final class MsgVariable implements Serializable {

  public static final String CLIENT_NAME = "client_name";

  public static final String TIME = "time";

  public static final String CLIENT_DESCRIPTION = "client_description";

  public static final String USER_EMAIL = "user_email";

  public static final String VERIFY_CODE = "verify_code";

  public static final String EXPIRE_DAYS = "expire_days";

  public static final String PASSWORD = "password";

  public static final String TEST = "test";

  public static final String EXPIRE_TIME_KEY = "expire_time";

  public static final int TIME_TO_LIVE = 1;
}
