package cn.tolim.brainid.communal.geo.maxmind;

import cn.tolim.brainid.communal.geo.GeoLocationProviderConfig;
import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class MaxmindProviderConfig extends GeoLocationProviderConfig.GeoLocationConfig {

  @JsonPropertyEncrypt
  @NotEmpty(message = "{validation.communal.maxmind.password.required}")
  private String sessionKey;
}
