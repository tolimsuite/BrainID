package cn.tolim.brainid.auth.oidc;

import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;

public record InternalOidcProvider(
    AuthorizationServerSettings settings,
    RegisteredClientRepository clientRepository,
    OAuth2AuthorizationService authorizationService,
    InternalJwkSource jwkSource,
    SessionAuthorizationIndex sessionIndex) {}
