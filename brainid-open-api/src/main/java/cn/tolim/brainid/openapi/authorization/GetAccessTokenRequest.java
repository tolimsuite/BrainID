package cn.tolim.brainid.openapi.authorization;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Access token authorization")
public class GetAccessTokenRequest implements Serializable {

  @JsonProperty(value = "client_id")
  @Schema(description = "Client ID")
  private String clientId;

  @JsonProperty(value = "client_secret")
  @Schema(description = "Client secret")
  private String clientSecret;
}
