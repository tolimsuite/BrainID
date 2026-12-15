package cn.tolim.brainid.application.cas.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.util.Set;
import lombok.Data;

@Data
@Schema(description = "CAS configuration response")
public class AppCasConfigGetResult implements Serializable {

  @Schema(description = "Application ID")
  private String appId;

  @Schema(description = "SSO login URL")
  private String initLoginUrl;

  @Schema(description = "Allowed CAS service URLs")
  private Set<String> serviceUrls;

  @Schema(description = "Service ticket TTL in seconds")
  private String ticketTimeToLive;

  @Schema(description = "Proxy granting ticket TTL in seconds")
  private String pgtTimeToLive;

  @Schema(description = "Protocol endpoints")
  private AppCasProtocolEndpoint protocolEndpoint;
}
