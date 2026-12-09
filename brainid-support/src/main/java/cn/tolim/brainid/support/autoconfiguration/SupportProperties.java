package cn.tolim.brainid.support.autoconfiguration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

@Data
@ConfigurationProperties(prefix = SupportProperties.DEFAULT_PREFIX)
public class SupportProperties {

  public static final String DEFAULT_PREFIX = "brainid";

  @NestedConfigurationProperty private Server server = new Server();

  @NestedConfigurationProperty private Demo demo = new Demo();

  @NestedConfigurationProperty private Security security = new Security();

  @Data
  public static class Server {
    private String consolePublicBaseUrl;
    private String portalPublicBaseUrl;
    private String openApiPublicBaseUrl;
  }

  @Data
  public static class Demo {
    private Boolean open = Boolean.FALSE;
  }

  @Data
  public static class Security {
    @NestedConfigurationProperty private Jump jump = new Jump();

    @Data
    public static class Jump {
      private String defaultRedirectUrl;
    }
  }
}
