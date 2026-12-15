package cn.tolim.brainid.application.cas.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "CAS protocol endpoints")
public class AppCasProtocolEndpoint implements Serializable {

  @Serial private static final long serialVersionUID = -2261602995152894964L;

  @Schema(description = "CAS login endpoint")
  private String idpLoginEndpoint;

  @Schema(description = "CAS logout endpoint")
  private String idpLogoutEndpoint;

  @Schema(description = "CAS 2.0 serviceValidate endpoint")
  private String idpServiceValidateEndpoint;

  @Schema(description = "CAS 3.0 p3/serviceValidate endpoint")
  private String idpP3ServiceValidateEndpoint;

  @Schema(description = "CAS 1.0 validate endpoint")
  private String idpValidateEndpoint;

  @Schema(description = "CAS 2.0 proxy endpoint")
  private String idpProxyEndpoint;

  @Schema(description = "CAS 2.0 proxyValidate endpoint")
  private String idpProxyValidateEndpoint;

  @Schema(description = "CAS 3.0 p3/proxyValidate endpoint")
  private String idpP3ProxyValidateEndpoint;
}
