package cn.tolim.brainid.identitysource.dingtalk;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class DingTalkConstants {

  public static final String LOGGER_NAME = "dingtalk-identity";

  public static final String ZH_CN = "zh_CN";

  public static final long CURSOR = 0L;

  public static final long SIZE = 100L;

  public static final String DOMAIN = "https://oapi.dingtalk.com";

  public static final String DEPARTMENT_LIST = DOMAIN + "/topapi/v2/department/listsub";

  public static final String DEPARTMENT_GET = DOMAIN + "/topapi/v2/department/get";

  public static final String USER_LIST = DOMAIN + "/topapi/v2/user/list";

  public static final String GET_USER = DOMAIN + "/topapi/v2/user/get";

  public static final String DING_TALK_ACCESS_TOKEN = "ding_talk_access_token" + COLON;
}
