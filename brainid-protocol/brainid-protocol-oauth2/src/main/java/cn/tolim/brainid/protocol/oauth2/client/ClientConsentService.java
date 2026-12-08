package cn.tolim.brainid.protocol.oauth2.client;

import java.util.List;

import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.repository.ClientRepository;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsent;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;

public final class ClientConsentService implements OAuth2AuthorizationConsentService {

    private final ClientRepository clients;

    public ClientConsentService(ClientRepository clients) {
        this.clients = clients;
    }

    @Override
    public void save(OAuth2AuthorizationConsent authorizationConsent) {
        clients.grantConsent(
                ClientIds.parse(authorizationConsent.getRegisteredClientId()),
                authorizationConsent.getPrincipalName(),
                List.copyOf(authorizationConsent.getScopes()));
    }

    @Override
    public void remove(OAuth2AuthorizationConsent authorizationConsent) {
        long clientId = ClientIds.parse(authorizationConsent.getRegisteredClientId());
        String subjectId = authorizationConsent.getPrincipalName();
        if (clients.findConsent(clientId, subjectId).isPresent()) {
            clients.revokeConsent(clientId, subjectId);
        }
    }

    @Override
    public OAuth2AuthorizationConsent findById(String registeredClientId, String principalName) {
        long clientId = ClientIds.parse(registeredClientId);
        return clients.findConsent(clientId, principalName)
                .map(consent -> toAuthorizationConsent(registeredClientId, principalName, consent))
                .orElse(null);
    }

    private static OAuth2AuthorizationConsent toAuthorizationConsent(
            String registeredClientId, String principalName, ClientConsent consent) {
        OAuth2AuthorizationConsent.Builder builder =
                OAuth2AuthorizationConsent.withId(registeredClientId, principalName);
        consent.scopes().forEach(builder::scope);
        return builder.build();
    }
}