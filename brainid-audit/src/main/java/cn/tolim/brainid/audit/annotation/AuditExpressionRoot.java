package cn.tolim.brainid.audit.annotation;

import cn.tolim.brainid.support.util.JsonUtils;
import lombok.AllArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@AllArgsConstructor
public class AuditExpressionRoot implements AuditExpressionOperations {

  @Override
  public Authentication getAuthentication() {
    return SecurityContextHolder.getContext().getAuthentication();
  }

  @Override
  public String toJsonString(Object object) {
    return JsonUtils.writeValueAsString(object);
  }
}
