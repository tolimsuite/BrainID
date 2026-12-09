package cn.tolim.brainid.openapi.authorization;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Access token response")
public class GetAccessTokenResponse {

  @JsonProperty(value = "access_token")
  @Schema(name = "access_token")
  private String accessToken;

  @JsonProperty(value = "expires_in")
  @Schema(name = "expires_in")
  private Integer expiresIn;

  @JsonProperty(value = "code")
  @Schema(name = "code")
  private String code;

  @JsonProperty(value = "msg")
  @Schema(name = "msg")
  private String msg;
}
