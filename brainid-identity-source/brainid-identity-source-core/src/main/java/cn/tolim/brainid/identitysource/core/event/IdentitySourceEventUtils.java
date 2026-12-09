package cn.tolim.brainid.identitysource.core.event;

import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.util.JsonUtils;
import org.springframework.data.redis.core.StringRedisTemplate;

public final class IdentitySourceEventUtils {

  public static final String IDENTITY_SOURCE_EVENT = "brainid-identity-source-event";

  private IdentitySourceEventUtils() {}

  public static void destroy(String id) {
    publish(new IdentitySourceEvent(id, IdentitySourceEventType.DESTROY));
  }

  public static void register(String id) {
    publish(new IdentitySourceEvent(id, IdentitySourceEventType.REGISTER));
  }

  public static void sync(String id) {
    publish(new IdentitySourceEvent(id, IdentitySourceEventType.SYNC));
  }

  private static void publish(IdentitySourceEvent event) {
    ApplicationContextHelp.getBean(StringRedisTemplate.class)
        .convertAndSend(IDENTITY_SOURCE_EVENT, JsonUtils.writeValueAsString(event));
  }
}
