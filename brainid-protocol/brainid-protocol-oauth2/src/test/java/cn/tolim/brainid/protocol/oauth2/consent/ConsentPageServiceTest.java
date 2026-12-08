package cn.tolim.brainid.protocol.oauth2.consent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import cn.tolim.brainid.application.error.ClientErrorCodes;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsent;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

class ConsentPageServiceTest {

    private static final String PRINCIPAL = "42";

    private final RegisteredClientRepository clients = mock(RegisteredClientRepository.class);
    private final OAuth2AuthorizationConsentService consents = mock(OAuth2AuthorizationConsentService.class);
    private final ConsentPageService service = new ConsentPageService(clients, consents);
    private final RegisteredClient client = RegisteredClient.withId("7")
            .clientId("reports-client")
            .clientName("Reporting Portal")
            .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://portal.example.com/callback")
            .scope("openid")
            .scope("profile")
            .scope("email")
            .build();

    @BeforeEach
    void setUp() {
        when(clients.findByClientId("reports-client")).thenReturn(client);
    }

    @Test
    void separatesNewlyRequestedScopesFromPreviouslyGrantedOnes() {
        when(consents.findById("7", PRINCIPAL)).thenReturn(consent("profile"));

        ConsentPageView view = service.load("reports-client", "openid profile email", PRINCIPAL);

        assertThat(view.clientName()).isEqualTo("Reporting Portal");
        assertThat(view.openidRequested()).isTrue();
        assertThat(view.newScopes()).containsExactly("email");
        assertThat(view.grantedScopes()).containsExactly("profile");
    }

    @Test
    void treatsEveryRequestedScopeAsNewWithoutExistingConsent() {
        ConsentPageView view = service.load("reports-client", "openid profile email", PRINCIPAL);

        assertThat(view.openidRequested()).isTrue();
        assertThat(view.newScopes()).containsExactly("profile", "email");
        assertThat(view.grantedScopes()).isEmpty();
    }

    @Test
    void deduplicatesTheScopeListAndIgnoresBlankInput() {
        assertThat(service.load("reports-client", "  profile   profile ", PRINCIPAL).newScopes())
                .containsExactly("profile");
        assertThat(service.load("reports-client", "   ", PRINCIPAL).newScopes()).isEmpty();
        assertThat(service.load("reports-client", null, PRINCIPAL).newScopes()).isEmpty();
    }

    @Test
    void fallsBackToTheClientIdWhenTheClientHasNoName() {
        RegisteredClient unnamed = mock(RegisteredClient.class);
        when(unnamed.getId()).thenReturn("8");
        when(unnamed.getClientId()).thenReturn("unnamed-client");
        when(unnamed.getClientName()).thenReturn(null);
        when(clients.findByClientId("unnamed-client")).thenReturn(unnamed);

        assertThat(service.load("unnamed-client", "profile", PRINCIPAL).clientName())
                .isEqualTo("unnamed-client");
    }

    @Test
    void rejectsAnUnregisteredClient() {
        when(clients.findByClientId("unknown-client")).thenReturn(null);

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.load("unknown-client", "profile", PRINCIPAL))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(ClientErrorCodes.CLIENT_NOT_FOUND));
    }

    private static OAuth2AuthorizationConsent consent(String... scopes) {
        OAuth2AuthorizationConsent.Builder builder = OAuth2AuthorizationConsent.withId("7", PRINCIPAL);
        List.of(scopes).forEach(builder::scope);
        return builder.build();
    }
}