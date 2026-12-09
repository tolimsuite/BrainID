package cn.tolim.brainid.support.security.authentication;

import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.servlet.http.HttpServletRequest;
import java.io.Serial;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WebAuthenticationDetails
    extends org.springframework.security.web.authentication.WebAuthenticationDetails {

  @Serial private static final long serialVersionUID = 5556479135569165620L;

  private final GeoLocation geoLocation;

  @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
  private final LocalDateTime authenticationTime;

  private final UserAgent userAgent;

  private AuthenticationProvider authenticationProvider;

  public WebAuthenticationDetails(
      HttpServletRequest request, UserAgent userAgent, GeoLocation geoLocation) {
    super(request);
    this.userAgent = userAgent;
    this.geoLocation = geoLocation;
    this.authenticationTime = LocalDateTime.now();
  }

  public WebAuthenticationDetails(
      String remoteAddress,
      String sessionId,
      UserAgent userAgent,
      GeoLocation geoLocation,
      AuthenticationProvider authenticationProvider,
      LocalDateTime authenticationTime) {
    super(remoteAddress, sessionId);
    this.userAgent = userAgent;
    this.geoLocation = geoLocation;
    this.authenticationProvider = authenticationProvider;
    this.authenticationTime = authenticationTime;
  }
}
