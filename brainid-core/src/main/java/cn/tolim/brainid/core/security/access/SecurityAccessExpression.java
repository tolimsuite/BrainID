package cn.tolim.brainid.core.security.access;

import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import java.util.Objects;

public class SecurityAccessExpression {

  public boolean hasAuthority(Object authority) {
    if (Objects.isNull(authority)) {
      return false;
    }
    UserType userType = SecurityUtils.getCurrentUserType();
    return userType != null && userType.equals(authority);
  }
}
