package cn.tolim.brainid.openapi.authorization;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import lombok.Data;

@Data
public class AccessToken implements Serializable {

  @JsonProperty(value = "client_id")
  private String clientId;

  @JsonProperty(value = "value")
  private String value;

  @JsonProperty(value = "expires_in")
  private Integer expiresIn;

  public AccessToken() {}

  public AccessToken(String clientId, String value, Integer expiresIn) {
    this.clientId = clientId;
    this.value = value;
    this.expiresIn = expiresIn;
  }
}
