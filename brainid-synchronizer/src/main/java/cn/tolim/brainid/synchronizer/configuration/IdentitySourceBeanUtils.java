package cn.tolim.brainid.synchronizer.configuration;

import org.apache.commons.codec.digest.DigestUtils;

public class IdentitySourceBeanUtils {

  public static String getSourceBeanName(String id) {
    return "identitySourceBean_" + DigestUtils.md5Hex(id);
  }
}
