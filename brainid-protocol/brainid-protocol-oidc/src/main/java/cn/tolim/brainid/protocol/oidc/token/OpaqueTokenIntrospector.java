package cn.tolim.brainid.protocol.oidc.token;

import static org.springframework.security.oauth2.server.authorization.OAuth2TokenType.ACCESS_TOKEN;

import cn.tolim.brainid.support.i18n.Messages;
import java.time.Instant;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.core.OAuth2TokenIntrospectionClaimNames;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OAuth2IntrospectionAuthenticatedPrincipal;
import org.springframework.util.CollectionUtils;

public class OpaqueTokenIntrospector
    implements org.springframework.security.oauth2.server.resource.introspection
        .OpaqueTokenIntrospector {

  private static final String AUTHORITY_PREFIX = "SCOPE_";

  private final Logger logger = LoggerFactory.getLogger(OpaqueTokenIntrospector.class);

  public OpaqueTokenIntrospector(OAuth2AuthorizationService authorizationService) {
    this.authorizationService = authorizationService;
  }

  @Override
  public OAuth2AuthenticatedPrincipal introspect(String token) {
    OAuth2Authorization authorization = authorizationService.findByToken(token, ACCESS_TOKEN);
    if (authorization == null) {
      this.logger.trace(Messages.get("log.protocol.oidc.token_inactive"));
      throw new BadOpaqueTokenException(Messages.get("error.protocol.oidc.token_inactive"));
    }
    OAuth2Authorization.Token<OAuth2Token> authorizedToken = authorization.getToken(token);
    if (!Objects.isNull(authorizedToken) && !authorizedToken.isActive()) {
      this.logger.trace(Messages.get("log.protocol.oidc.token_inactive"));
      throw new BadOpaqueTokenException(Messages.get("error.protocol.oidc.token_inactive"));
    }
    if (!Objects.isNull(authorizedToken) && !CollectionUtils.isEmpty(authorizedToken.getClaims())) {
      Map<String, Object> readValue = new HashMap<>(authorizedToken.getClaims());
      return convertClaimsSet(readValue);
    }
    return null;
  }

  private OAuth2AuthenticatedPrincipal convertClaimsSet(Map<String, Object> claims) {
    claims.computeIfPresent(
        OAuth2TokenIntrospectionClaimNames.AUD,
        (k, v) -> {
          if (v instanceof String) {
            return Collections.singletonList(v);
          }
          return v;
        });
    claims.computeIfPresent(OAuth2TokenIntrospectionClaimNames.CLIENT_ID, (k, v) -> v.toString());
    claims.computeIfPresent(
        OAuth2TokenIntrospectionClaimNames.EXP,
        (k, v) -> Instant.ofEpochSecond(((Number) v).longValue()));
    claims.computeIfPresent(
        OAuth2TokenIntrospectionClaimNames.IAT,
        (k, v) -> Instant.ofEpochSecond(((Number) v).longValue()));

    claims.computeIfPresent(OAuth2TokenIntrospectionClaimNames.ISS, (k, v) -> v.toString());
    claims.computeIfPresent(
        OAuth2TokenIntrospectionClaimNames.NBF,
        (k, v) -> Instant.ofEpochSecond(((Number) v).longValue()));
    Collection<GrantedAuthority> authorities = new ArrayList<>();
    claims.computeIfPresent(
        OAuth2TokenIntrospectionClaimNames.SCOPE,
        (k, v) -> {
          if (v instanceof String) {
            Collection<String> scopes = Arrays.asList(((String) v).split(" "));
            for (String scope : scopes) {
              authorities.add(new SimpleGrantedAuthority(AUTHORITY_PREFIX + scope));
            }
            return scopes;
          }
          return v;
        });
    return new OAuth2IntrospectionAuthenticatedPrincipal(claims, authorities);
  }

  private final OAuth2AuthorizationService authorizationService;
}
