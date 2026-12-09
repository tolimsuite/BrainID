package cn.tolim.brainid.application.oidc.model;

import cn.tolim.brainid.application.core.AbstractProtocolConfig;
import com.nimbusds.jose.jwk.JWK;
import java.io.Serial;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.SuperBuilder;
import org.springframework.util.CollectionUtils;

@EqualsAndHashCode(callSuper = true)
@Data
@SuperBuilder
public class OidcProtocolConfig extends AbstractProtocolConfig {

  @Serial private static final long serialVersionUID = -3671812647788723766L;

  private Set<String> clientAuthMethods;

  private Set<String> authGrantTypes;

  private Set<String> responseTypes;

  private Set<String> redirectUris;

  private Set<String> postLogoutRedirectUris;

  private Set<String> grantScopes;

  private Boolean requireAuthConsent;

  private Boolean requireProofKey;

  private String tokenEndpointAuthSigningAlgorithm;

  private Duration authorizationCodeTimeToLive;

  private Duration deviceCodeTimeToLive;

  private Duration refreshTokenTimeToLive;

  private Duration idTokenTimeToLive;

  private Duration accessTokenTimeToLive;

  private String idTokenSignatureAlgorithm;

  private String accessTokenFormat;

  private Boolean reuseRefreshToken;

  private List<JWK> jwks;

  private Boolean configured;

  public Set<String> getRedirectUris() {
    return CollectionUtils.isEmpty(redirectUris) ? Set.of() : redirectUris;
  }

  public Set<String> getPostLogoutRedirectUris() {
    return CollectionUtils.isEmpty(postLogoutRedirectUris) ? Set.of() : postLogoutRedirectUris;
  }

  public Set<String> getGrantScopes() {
    return CollectionUtils.isEmpty(grantScopes) ? Set.of() : grantScopes;
  }

  public Set<String> getClientAuthMethods() {
    return CollectionUtils.isEmpty(clientAuthMethods) ? Set.of() : clientAuthMethods;
  }

  public Set<String> getResponseTypes() {
    return CollectionUtils.isEmpty(responseTypes) ? Set.of() : responseTypes;
  }

  public List<JWK> getJwks() {
    return CollectionUtils.isEmpty(jwks) ? List.of() : jwks;
  }
}
