package cn.tolim.brainid.protocol.oidc.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;

class OAuth2AuthorizationImplicitRequestAuthenticationValidatorTest {

  private final OAuth2AuthorizationImplicitRequestAuthenticationValidator validator =
      new OAuth2AuthorizationImplicitRequestAuthenticationValidator();

  @Test
  void acceptsFragmentResponseMode() {
    assertThatCode(() -> validator.accept(context("fragment"))).doesNotThrowAnyException();
  }

  @Test
  void acceptsQueryResponseMode() {
    assertThatCode(() -> validator.accept(context("query"))).doesNotThrowAnyException();
  }

  @Test
  void acceptsMissingResponseMode() {
    assertThatCode(() -> validator.accept(context(null))).doesNotThrowAnyException();
  }

  @Test
  void rejectsUnsupportedResponseMode() {
    assertThatThrownBy(() -> validator.accept(context("form_post")))
        .isInstanceOf(OAuth2AuthorizationImplicitRequestAuthenticationException.class)
        .satisfies(
            exception ->
                assertThat(
                        ((OAuth2AuthorizationImplicitRequestAuthenticationException) exception)
                            .getError()
                            .getErrorCode())
                    .isEqualTo(OAuth2ErrorCodes.INVALID_REQUEST));
  }

  private static OAuth2AuthorizationImplicitRequestAuthenticationContext context(
      String responseMode) {
    RegisteredClient registeredClient =
        RegisteredClient.withId("registered-client")
            .clientId("client-id")
            .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
            .authorizationGrantType(OAuth2AuthorizationImplicitRequestAuthenticationProvider.IMPLICIT)
            .redirectUri("https://app.example.com/callback")
            .scope("openid")
            .build();
    OAuth2AuthorizationImplicitRequestAuthenticationToken token =
        new OAuth2AuthorizationImplicitRequestAuthenticationToken(
            "https://sso.example.com/oauth2/authorize",
            "client-id",
            UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of()),
            "https://app.example.com/callback",
            "state",
            Set.of("openid"),
            Set.of("id_token"),
            responseMode,
            Map.of());
    return OAuth2AuthorizationImplicitRequestAuthenticationContext.with(token)
        .registeredClient(registeredClient)
        .build();
  }
}
