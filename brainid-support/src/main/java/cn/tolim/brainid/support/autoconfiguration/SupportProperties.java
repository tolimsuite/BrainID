package cn.tolim.brainid.support.autoconfiguration;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

@Data
@ConfigurationProperties(prefix = SupportProperties.DEFAULT_PREFIX)
public class SupportProperties {

  public static final String DEFAULT_PREFIX = "brainid";

  @NestedConfigurationProperty private Server server = new Server();

  @NestedConfigurationProperty private Security security = new Security();

  @Data
  public static class Server {
    private String authPublicBaseUrl = "";
    private String mgtPublicBaseUrl = "";
    private String portalPublicBaseUrl = "";
    private String openApiPublicBaseUrl = "";
    private List<String> trustedProxyCidrs = new ArrayList<>();
  }

  @Data
  public static class Security {
    @NestedConfigurationProperty private Jump jump = new Jump();

    private int rateLimitLogin = 20;
    private int rateLimitOtpSend = 5;
    private int rateLimitOtpVerify = 30;

    @Data
    public static class Jump {
      private String defaultRedirectUrl;
    }
  }
}
