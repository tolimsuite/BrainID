package cn.tolim.brainid.protocol.saml;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SamlAuthnRequest implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  private String id;

  private String issuer;

  private String destination;

  private String assertionConsumerServiceUrl;

  private String relayState;

  private Instant issueInstant;
}
