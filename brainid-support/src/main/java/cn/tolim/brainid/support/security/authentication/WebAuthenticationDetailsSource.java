package cn.tolim.brainid.support.security.authentication;

import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.security.web.ClientIpResolver;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AuthenticationDetailsSource;
import org.springframework.util.Assert;

public class WebAuthenticationDetailsSource
    implements AuthenticationDetailsSource<HttpServletRequest, WebAuthenticationDetails> {

  private final GeoLocationParser geoLocationParser;
  private final UserAgentParser userAgentParser;
  private final ClientIpResolver clientIpResolver;

  public WebAuthenticationDetailsSource(
      GeoLocationParser geoLocationParser,
      UserAgentParser userAgentParser,
      ClientIpResolver clientIpResolver) {
    Assert.notNull(geoLocationParser, "geoLocationParser must not be null");
    Assert.notNull(userAgentParser, "userAgentParser must not be null");
    Assert.notNull(clientIpResolver, "clientIpResolver must not be null");
    this.geoLocationParser = geoLocationParser;
    this.userAgentParser = userAgentParser;
    this.clientIpResolver = clientIpResolver;
  }

  @Override
  public WebAuthenticationDetails buildDetails(HttpServletRequest context) {
    UserAgent userAgent = userAgentParser.getUserAgent(context);
    GeoLocation geoLocation = geoLocationParser.getGeoLocation(clientIpResolver.resolve(context));
    return new WebAuthenticationDetails(context, userAgent, geoLocation);
  }
}
