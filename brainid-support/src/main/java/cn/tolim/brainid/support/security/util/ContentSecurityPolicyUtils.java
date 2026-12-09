package cn.tolim.brainid.support.security.util;

import com.shapesecurity.salvation2.Policy;

public final class ContentSecurityPolicyUtils {

  private ContentSecurityPolicyUtils() {}

  public static Policy parse(String serializedPolicy) {
    return Policy.parseSerializedCSP(
        serializedPolicy,
        (severity, message, type, index) -> {
          throw new IllegalArgumentException(message);
        });
  }
}
