package cn.tolim.brainid.mgt.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;

class MgtSessionSerializationTest {

  private static final String SECURITY_CONTEXT_KEY = "SPRING_SECURITY_CONTEXT";

  @Test
  void roundTripsTheSecurityContext() {
    UserDetails user =
        new UserDetails(
            "admin-1",
            "parsonbyte",
            "",
            UserType.ADMIN,
            true,
            true,
            true,
            true,
            List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    GeoLocation geoLocation = new GeoLocation();
    geoLocation.setIp("127.0.0.1");
    UserAgent userAgent = new UserAgent();
    userAgent.setBrowser("Chrome");
    WebAuthenticationDetails details =
        new WebAuthenticationDetails(
            "127.0.0.1",
            "session-1",
            userAgent,
            geoLocation,
            AuthenticationProvider.USERNAME_PASSWORD,
            LocalDateTime.of(2026, 1, 1, 12, 0));
    UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
    authentication.setDetails(details);
    SecurityContext context = new SecurityContextImpl(authentication);
    Map<String, Object> attributes = new HashMap<>();
    attributes.put(SECURITY_CONTEXT_KEY, context);

    RedisSerializer<Object> serializer =
        MgtSecurityConfiguration.sessionRedisSerializer(getClass().getClassLoader());
    Object deserialized = serializer.deserialize(serializer.serialize(attributes));

    @SuppressWarnings("unchecked")
    Map<String, Object> restoredAttributes = (Map<String, Object>) deserialized;
    SecurityContext restoredContext =
        (SecurityContext) restoredAttributes.get(SECURITY_CONTEXT_KEY);
    UserDetails restoredUser = (UserDetails) restoredContext.getAuthentication().getPrincipal();
    assertThat(restoredUser.getId()).isEqualTo("admin-1");
    assertThat(restoredUser.getUserType()).isEqualTo(UserType.ADMIN);
    WebAuthenticationDetails restoredDetails =
        (WebAuthenticationDetails) restoredContext.getAuthentication().getDetails();
    assertThat(restoredDetails.getRemoteAddress()).isEqualTo("127.0.0.1");
    assertThat(restoredDetails.getGeoLocation().getIp()).isEqualTo("127.0.0.1");
  }
}
