package cn.tolim.brainid.protocol.form.client;

import cn.tolim.brainid.protocol.core.RegisteredClient;
import java.time.Instant;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FormRegisteredClient implements RegisteredClient {

  private String id;

  private String code;

  private String clientId;

  private String clientName;

  private Instant clientIdIssuedAt;

  private String clientSecret;

  private Instant clientSecretExpiresAt;
}
