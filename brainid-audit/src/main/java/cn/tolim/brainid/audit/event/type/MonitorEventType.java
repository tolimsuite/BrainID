package cn.tolim.brainid.audit.event.type;

import static cn.tolim.brainid.audit.event.ConsoleResource.SESSION_RESOURCE;

import cn.tolim.brainid.audit.event.Type;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;

public class MonitorEventType {

  public static Type DOWN_LINE_SESSION =
      new Type(
          "brainid:event:monitor:down_line_session",
          "Terminate session",
          SESSION_RESOURCE,
          List.of(UserType.ADMIN));
}
