package cn.tolim.brainid.application.saml.model;

import cn.tolim.brainid.application.core.AbstractProtocolConfig;
import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import java.io.Serial;
import java.time.Duration;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.SuperBuilder;

@EqualsAndHashCode(callSuper = true)
@Data
@SuperBuilder
public class SamlProtocolConfig extends AbstractProtocolConfig {

  @Serial private static final long serialVersionUID = -3761812647788723766L;

  private String spEntityId;

  private String acsUrl;

  private SamlNameIdFormat nameIdFormat;

  private SamlNameIdValueType nameIdValueType;

  private Duration assertionTimeToLive;

  private Boolean signAssertion;

  private String sloUrl;

  private String spSigningCertificate;

  private Boolean requireSignedRequests;

  private Boolean encryptAssertion;

  private String spEncryptionCertificate;

  private String signingPrivateKey;

  private String signingCertificate;

  private Boolean configured;
}
