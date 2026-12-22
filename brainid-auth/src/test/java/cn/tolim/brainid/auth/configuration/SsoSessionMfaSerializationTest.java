package cn.tolim.brainid.auth.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.auth.mfa.MfaChallengeState;
import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.web.useragent.UserAgent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

class SsoSessionMfaSerializationTest {

  @Test
  void roundTripsThePendingMfaChallengeThroughTheSessionSerializer() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr("127.0.0.1");
    UserDetails principal =
        new UserDetails(
            "user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    UsernamePasswordAuthenticationToken authentication =
        UsernamePasswordAuthenticationToken.authenticated(
            principal, null, principal.getAuthorities());
    WebAuthenticationDetails details =
        new WebAuthenticationDetails(
            request,
            new UserAgent(),
            GeoLocation.builder().ip("127.0.0.1").provinceCode("220000").build());
    details.setAuthenticationProvider(
        new AuthenticationProvider("username_password", "Username password"));
    authentication.setDetails(details);

    MfaChallengeState state = new MfaChallengeState();
    state.setChallengeId("challenge-1");
    state.setAuthentication(authentication);
    state.setRememberMe(true);
    state.setExpiresAt(Instant.parse("2026-01-01T00:05:00Z"));
    state.setMethods(List.of(MfaMethod.SMS, MfaMethod.EMAIL, MfaMethod.OTP));

    RedisSerializer<Object> serializer =
        SsoSecurityConfiguration.sessionRedisSerializer(getClass().getClassLoader());
    Object restored = serializer.deserialize(serializer.serialize(state));

    assertThat(restored).isInstanceOf(MfaChallengeState.class);
    MfaChallengeState restoredState = (MfaChallengeState) restored;
    assertThat(restoredState.isRememberMe()).isTrue();
    assertThat(restoredState.getMethods()).containsExactly(MfaMethod.SMS, MfaMethod.EMAIL, MfaMethod.OTP);
    assertThat(restoredState.getChallengeId()).isEqualTo("challenge-1");
    assertThat(restoredState.getAuthentication()).isNotNull();
    assertThat(restoredState.getAuthentication().getName()).isEqualTo("alice");
    assertThat(((UserDetails) restoredState.getAuthentication().getPrincipal()).getId())
        .isEqualTo("user-1");
    WebAuthenticationDetails restoredDetails =
        (WebAuthenticationDetails) restoredState.getAuthentication().getDetails();
    assertThat(restoredDetails.getGeoLocation().getProvinceCode()).isEqualTo("220000");
    assertThat(restoredDetails.getAuthenticationProvider().getType())
        .isEqualTo("username_password");
  }
}
