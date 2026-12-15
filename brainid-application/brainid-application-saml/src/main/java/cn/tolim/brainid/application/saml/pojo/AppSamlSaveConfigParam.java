package cn.tolim.brainid.application.saml.pojo;

import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
@Schema(description = "SAML application configuration parameters")
public class AppSamlSaveConfigParam implements Serializable {

  @Serial private static final long serialVersionUID = 7257798528680745282L;

  @Schema(description = "Initiate login URL")
  private String initLoginUrl;

  @NotBlank(message = "{validation.application.saml.sp_entity_id.required}")
  @Schema(description = "Service provider entity ID")
  private String spEntityId;

  @NotBlank(message = "{validation.application.saml.acs_url.required}")
  @URL(message = "{validation.application.saml.acs_url.invalid}")
  @Schema(description = "Assertion consumer service URL")
  private String acsUrl;

  @NotNull(message = "{validation.application.saml.name_id_format.required}")
  @Schema(description = "NameID format")
  private SamlNameIdFormat nameIdFormat;

  @NotNull(message = "{validation.application.saml.name_id_value_type.required}")
  @Schema(description = "NameID value type")
  private SamlNameIdValueType nameIdValueType;

  @NotNull(message = "{validation.application.saml.assertion_ttl.required}")
  @Min(value = 60, message = "{validation.application.saml.assertion_ttl.range}")
  @Max(value = 3600, message = "{validation.application.saml.assertion_ttl.range}")
  @Schema(description = "Assertion TTL in seconds")
  private Integer assertionTimeToLive;

  @NotNull(message = "{validation.application.saml.sign_assertion.required}")
  @Schema(description = "Sign assertions")
  private Boolean signAssertion;

  @URL(message = "{validation.application.saml.slo_url.invalid}")
  @Schema(description = "Service provider single logout URL")
  private String sloUrl;

  @Schema(description = "Service provider signing certificate in PEM format")
  private String spSigningCertificate;

  @NotNull(message = "{validation.application.saml.require_signed_requests.required}")
  @Schema(description = "Require signed SAML requests")
  private Boolean requireSignedRequests;

  @AssertTrue(message = "{validation.application.saml.signing_certificate.required}")
  public boolean isSigningConfigValid() {
    return !Boolean.TRUE.equals(requireSignedRequests)
        || (spSigningCertificate != null && !spSigningCertificate.isBlank());
  }

  @NotNull(message = "{validation.application.saml.encrypt_assertion.required}")
  @Schema(description = "Encrypt assertions")
  private Boolean encryptAssertion;

  @Schema(description = "Service provider encryption certificate in PEM format")
  private String spEncryptionCertificate;

  @AssertTrue(message = "{validation.application.saml.encryption_certificate.required}")
  public boolean isEncryptionConfigValid() {
    return !Boolean.TRUE.equals(encryptAssertion)
        || (spEncryptionCertificate != null && !spEncryptionCertificate.isBlank());
  }
}
