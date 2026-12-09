package cn.tolim.brainid.protocol.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.protocol.jwt.jackson.JwtAuthorizationModule;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.jackson.SecurityJacksonModules;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

class JwtAuthenticationSerializationTest {

  private final JsonMapper mapper =
      JsonMapper.builder()
          .addModules(
              SecurityJacksonModules.getModules(
                  getClass().getClassLoader(),
                  BasicPolymorphicTypeValidator.builder().allowIfSubType(JwtAuthentication.class)))
          .addModule(new JwtAuthorizationModule())
          .build();

  @Test
  void roundTripsJwtAuthentication() {
    Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
    JwtAuthentication authentication =
        JwtAuthentication.builder()
            .token("token-value")
            .issuer("https://idp.example.com")
            .subject("alice")
            .audience("app-code")
            .clientId("client-id")
            .principal(new UsernamePasswordAuthenticationToken("alice", null, List.of()))
            .issuedAt(issuedAt)
            .expiresAt(issuedAt.plusSeconds(300))
            .build();

    String json = mapper.writeValueAsString(authentication);
    JwtAuthentication restored = mapper.readValue(json, JwtAuthentication.class);

    assertThat(restored.getToken()).isEqualTo("token-value");
    assertThat(restored.getClientId()).isEqualTo("client-id");
    assertThat(restored.getAudience()).isEqualTo("app-code");
    assertThat(restored.getIssuedAt()).isEqualTo(issuedAt);
    assertThat(restored.getPrincipal().getPrincipal()).isEqualTo("alice");
  }
}
