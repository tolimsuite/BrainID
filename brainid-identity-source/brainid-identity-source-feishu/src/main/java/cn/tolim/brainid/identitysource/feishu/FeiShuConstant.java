package cn.tolim.brainid.identitysource.feishu;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class FeiShuConstant {

  public static final String LOGGER_NAME = "feishu-identity";

  public static final int PAGE_SIZE = 50;

  public static final String DOMAIN = "https://open.feishu.cn";

  public static final String APP_ACCESS_TOKEN_URL =
      DOMAIN + "/open-apis/auth/v3/app_access_token/internal";

  public static final String ACCESS_TOKEN_URL =
      DOMAIN + "/open-apis/auth/v3/tenant_access_token/internal";

  public static final String DEPARTMENT_LIST =
      DOMAIN + "/open-apis/contact/v3/departments/%s/children";

  public static final String DEPARTMENT_GET = DOMAIN + "/open-apis/contact/v3/departments/";

  public static final String USER_LIST = DOMAIN + "/open-apis/contact/v3/users/find_by_department";

  public static final String GET_USER = DOMAIN + "/open-apis/contact/v3/users/";

  public static final String FEI_SHU_ACCESS_TOKEN = "fei_shu_access_token" + COLON;
}
