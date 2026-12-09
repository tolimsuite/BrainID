package cn.tolim.brainid.audit.annotation;

import org.springframework.security.core.Authentication;

public interface AuditExpressionOperations {

  Authentication getAuthentication();

  String toJsonString(Object object);
}
