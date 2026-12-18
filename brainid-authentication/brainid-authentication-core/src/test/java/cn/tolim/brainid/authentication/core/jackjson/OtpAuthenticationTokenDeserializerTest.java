package cn.tolim.brainid.authentication.core.jackjson;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.jackson.CoreJacksonModule;
import tools.jackson.databind.DefaultTyping;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

class OtpAuthenticationTokenDeserializerTest {

  private final JsonMapper mapper =
      JsonMapper.builder()
          .activateDefaultTyping(
              BasicPolymorphicTypeValidator.builder().allowIfBaseType(Object.class).build(),
              DefaultTyping.NON_FINAL,
              JsonTypeInfo.As.PROPERTY)
          .addModule(new AuthenticationJacksonModule())
          .addModule(new CoreJacksonModule())
          .build();

  @Test
  void roundTripsAuthenticatedToken() {
    OtpAuthentication authentication =
        new OtpAuthentication(
            "alice", "alice@example.com", "mail", List.of(new SimpleGrantedAuthority("ROLE_USER")));

    String json = mapper.writeValueAsString(authentication);
    OtpAuthentication restored = mapper.readValue(json, OtpAuthentication.class);

    assertThat(restored.getPrincipal()).isEqualTo("alice");
    assertThat(restored.getRecipient()).isEqualTo("alice@example.com");
    assertThat(restored.getType()).isEqualTo("mail");
    assertThat(restored.isAuthenticated()).isTrue();
    assertThat(restored.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactlyInAnyOrder("ROLE_USER", "FACTOR_MAIL");
  }
}
