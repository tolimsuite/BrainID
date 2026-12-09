package cn.tolim.brainid.protocol.jwt.token;

import java.time.Duration;
import lombok.Builder;
import lombok.Data;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

@Data
@Builder
@RequiredArgsConstructor
public class IdTokenContext {

  @NonNull private String issuer;

  @NonNull private String subject;

  @NonNull private String audience;

  @NonNull private String sessionId;

  @NonNull private Duration idTokenTimeToLive;

  @NonNull private String privateKey;
}
