package cn.tolim.brainid.protocol.saml;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemorySamlReplayCache implements SamlReplayCache {

  private static final Duration TTL = Duration.ofMinutes(5);

  private final Map<String, Instant> processed = new ConcurrentHashMap<>();

  @Override
  public boolean markProcessed(String appId, String requestId) {
    Instant now = Instant.now();
    processed.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    return processed.putIfAbsent(appId + ":" + requestId, now.plus(TTL)) == null;
  }
}
