package cn.tolim.brainid.openapi.constant;

import static cn.tolim.brainid.support.constant.BrainIdConstants.V1_API_PATH;

public class OpenApiV1Constants {

  public static final String OPEN_API_V1_PATH = V1_API_PATH;

  public static final Integer ACCESS_TOKEN_EXPIRES_IN = 7200;

  public static final String OPEN_API_NAME = "Open API";

  public static final String AUTH_PATH = OPEN_API_V1_PATH + "/auth";

  public static final String ACCESS_TOKEN_PATH = AUTH_PATH + "/access_token";

  public static final String ACCOUNT_PATH = OPEN_API_V1_PATH + "/account";

  public static final String USER_PATH = ACCOUNT_PATH + "/user";

  public static final String ORGANIZATION_PATH = ACCOUNT_PATH + "/organization";

  public static final String APP_ACCOUNT_PATH = ACCOUNT_PATH + "/app/account";
}
