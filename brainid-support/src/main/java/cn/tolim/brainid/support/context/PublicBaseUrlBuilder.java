package cn.tolim.brainid.support.context;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import lombok.Data;
import org.springframework.util.Assert;

@Data
public class PublicBaseUrlBuilder {

  public static final String HTTPS = "https";
  public static final String HTTP = "http";

  private String scheme;

  private String serverName;

  private int port;

  public void setScheme(String scheme) {
    Assert.isTrue(
        "http".equals(scheme) || "https".equals(scheme),
        () -> "Unsupported scheme '" + scheme + "'");
    this.scheme = scheme;
  }

  public String getUrl() {
    StringBuilder sb = new StringBuilder();
    Assert.notNull(this.scheme, "scheme cannot be null");
    Assert.notNull(this.serverName, "serverName cannot be null");
    sb.append(this.scheme).append("://").append(this.serverName);

    if (this.port != (HTTP.equals(this.scheme) ? 80 : 443)) {
      sb.append(COLON).append(this.port);
    }
    return sb.toString();
  }
}
