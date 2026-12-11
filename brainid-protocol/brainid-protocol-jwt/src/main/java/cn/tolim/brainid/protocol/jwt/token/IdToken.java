package cn.tolim.brainid.protocol.jwt.token;

import java.time.Instant;
import lombok.Builder;
import lombok.Data;
import lombok.NonNull;

@Data
@Builder
public class IdToken {

  @NonNull private final String tokenValue;
  @NonNull private final Instant issuedAt;
  @NonNull private final Instant expiresAt;
}
