package cn.tolim.brainid.audit.event;

import cn.tolim.brainid.support.i18n.Messages;

public final class AuditLocalization {

  private static final String EVENT_PREFIX = "brainid:event:";
  private static final String RESOURCE_PREFIX = "brainid:event:resource:";

  private AuditLocalization() {}

  public static String eventTypeName(Type type) {
    return eventTypeName(type.getCode());
  }

  public static String eventTypeName(String code) {
    String suffix =
        code != null && code.startsWith(EVENT_PREFIX)
            ? code.substring(EVENT_PREFIX.length())
            : code;
    return Messages.get("display.audit.event." + normalize(suffix));
  }

  public static String resourceName(Resource resource) {
    return resourceName(resource.getCode());
  }

  public static String resourceName(String code) {
    String suffix =
        code != null && code.startsWith(RESOURCE_PREFIX)
            ? code.substring(RESOURCE_PREFIX.length())
            : code;
    return Messages.get("display.audit.resource." + normalize(suffix));
  }

  private static String normalize(String value) {
    return value == null ? "" : value.replace(':', '.');
  }
}
