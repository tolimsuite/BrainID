package cn.tolim.brainid.portal.configuration.security;

import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import tools.jackson.core.Version;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

public class PortalSessionJacksonModule extends JacksonModule {

  @Override
  public String getModuleName() {
    return PortalSessionJacksonModule.class.getName();
  }

  @Override
  public Version version() {
    return new Version(1, 0, 0, null, null, null);
  }

  @Override
  public void setupModule(JacksonModule.SetupContext context) {
    context.setMixIn(UserDetails.class, UserDetailsMixin.class);
    context.setMixIn(WebAuthenticationDetails.class, WebAuthenticationDetailsMixin.class);
  }

  @JsonDeserialize(using = ValueDeserializer.None.class)
  abstract static class UserDetailsMixin {

    @JsonCreator
    UserDetailsMixin(
        @JsonProperty("id") String id,
        @JsonProperty("username") String username,
        @JsonProperty("password") String password,
        @JsonProperty("userType") UserType userType,
        @JsonProperty("enabled") boolean enabled,
        @JsonProperty("accountNonExpired") boolean accountNonExpired,
        @JsonProperty("credentialsNonExpired") boolean credentialsNonExpired,
        @JsonProperty("accountNonLocked") boolean accountNonLocked,
        @JsonProperty("authorities") Collection<GrantedAuthority> authorities) {}
  }

  @JsonDeserialize(using = ValueDeserializer.None.class)
  abstract static class WebAuthenticationDetailsMixin {

    @JsonCreator
    WebAuthenticationDetailsMixin(
        @JsonProperty("remoteAddress") String remoteAddress,
        @JsonProperty("sessionId") String sessionId,
        @JsonProperty("userAgent") UserAgent userAgent,
        @JsonProperty("geoLocation") GeoLocation geoLocation,
        @JsonProperty("authenticationProvider") AuthenticationProvider authenticationProvider,
        @JsonProperty("authenticationTime") LocalDateTime authenticationTime) {}
  }
}
