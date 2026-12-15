package cn.tolim.brainid.application.saml.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "SAML protocol endpoints")
public class AppSamlProtocolEndpoint implements Serializable {

  @Serial private static final long serialVersionUID = -2261602995152894965L;

  @Schema(description = "SAML IdP entity ID")
  private String idpEntityId;

  @Schema(description = "SAML IdP metadata endpoint")
  private String idpMetadataEndpoint;

  @Schema(description = "SAML IdP SSO endpoint")
  private String idpSsoEndpoint;

  @Schema(description = "SAML IdP single logout endpoint")
  private String idpSloEndpoint;
}
