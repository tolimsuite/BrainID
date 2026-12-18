package cn.tolim.brainid.authentication.core.authentication;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class IdentityProviderAuthenticationTest {

  @Test
  void addsIdentityProviderFactorWhenAuthenticated() {
    IdentityProviderAuthentication authentication =
        new IdentityProviderAuthentication(
            "alice",
            IdentityProviderType.FEISHU_OAUTH,
            "provider-id",
            List.of(new SimpleGrantedAuthority("ROLE_USER")));

    assertThat(authentication.getAuthorities())
        .anyMatch(FactorGrantedAuthority.class::isInstance);
    assertThat(authentication.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactlyInAnyOrder("ROLE_USER", "FACTOR_FEISHU_OAUTH");
  }

  @Test
  void preservesExistingFactorAuthority() {
    FactorGrantedAuthority existing =
        FactorGrantedAuthority.withAuthority("FACTOR_DINGTALK_OAUTH")
            .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
            .build();

    IdentityProviderAuthentication authentication =
        new IdentityProviderAuthentication(
            "alice", IdentityProviderType.FEISHU_OAUTH, "provider-id", List.of(existing));

    assertThat(authentication.getAuthorities()).containsExactly(existing);
  }
}
