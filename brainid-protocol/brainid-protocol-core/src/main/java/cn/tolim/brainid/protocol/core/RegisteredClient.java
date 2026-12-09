package cn.tolim.brainid.protocol.core;

import java.io.Serializable;
import java.time.Instant;

public interface RegisteredClient extends Serializable {

  String getId();

  String getCode();

  String getClientId();

  String getClientName();

  Instant getClientIdIssuedAt();

  String getClientSecret();

  Instant getClientSecretExpiresAt();
}
