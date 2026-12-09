package cn.tolim.brainid.protocol.jwt.token;

import java.time.Instant;
import lombok.Builder;
import lombok.Data;
import lombok.NonNull;
import lombok.extern.jackson.Jacksonized;

@Data
@Builder
@Jacksonized
public class IdToken {

  @NonNull private final String tokenValue;
  @NonNull private final Instant issuedAt;
  @NonNull private final Instant expiresAt;
}
