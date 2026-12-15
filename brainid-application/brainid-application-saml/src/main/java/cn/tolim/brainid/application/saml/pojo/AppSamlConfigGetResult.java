package cn.tolim.brainid.application.saml.pojo;

import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "SAML configuration response")
public class AppSamlConfigGetResult implements Serializable {

  @Schema(description = "Application ID")
  private String appId;

  @Schema(description = "SSO login URL")
  private String initLoginUrl;

  @Schema(description = "Service provider entity ID")
  private String spEntityId;

  @Schema(description = "Assertion consumer service URL")
  private String acsUrl;

  @Schema(description = "NameID format")
  private SamlNameIdFormat nameIdFormat;

  @Schema(description = "NameID value type")
  private SamlNameIdValueType nameIdValueType;

  @Schema(description = "Assertion TTL in seconds")
  private String assertionTimeToLive;

  @Schema(description = "Sign assertions")
  private Boolean signAssertion;

  @Schema(description = "Service provider single logout URL")
  private String sloUrl;

  @Schema(description = "Service provider signing certificate in PEM format")
  private String spSigningCertificate;

  @Schema(description = "Require signed SAML requests")
  private Boolean requireSignedRequests;

  @Schema(description = "Encrypt assertions")
  private Boolean encryptAssertion;

  @Schema(description = "Service provider encryption certificate in PEM format")
  private String spEncryptionCertificate;

  @Schema(description = "Protocol endpoints")
  private AppSamlProtocolEndpoint protocolEndpoint;
}
