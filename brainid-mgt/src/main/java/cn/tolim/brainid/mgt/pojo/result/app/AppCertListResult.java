package cn.tolim.brainid.mgt.pojo.result.app;

import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "App certificate list response")
public class AppCertListResult {

  @Parameter(description = "Certificate ID")
  private String id;

  @Parameter(description = "App ID")
  private String appId;

  @Parameter(description = "Signature algorithm")
  private String signAlgo;

  @Parameter(description = "Private key length")
  private Integer keyLong;

  @Parameter(description = "Certificate")
  private String cert;

  @Parameter(description = "Usage type")
  private AppCertUsingType usingType;
}
