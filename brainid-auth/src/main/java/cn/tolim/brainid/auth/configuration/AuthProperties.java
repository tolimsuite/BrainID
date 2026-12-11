package cn.tolim.brainid.auth.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "brainid.auth")
@Data
public class AuthProperties {

  @NestedConfigurationProperty private Clients clients = new Clients();

  @Data
  public static class Clients {
    private String portalSecret;
    private String mgtSecret;
  }
}
