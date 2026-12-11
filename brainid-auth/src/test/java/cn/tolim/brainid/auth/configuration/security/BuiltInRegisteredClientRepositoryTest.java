package cn.tolim.brainid.auth.configuration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

class BuiltInRegisteredClientRepositoryTest {

  private static final String APP_CLIENT_ID = "app-client";
  private static final String APP_CLIENT_REGISTRATION_ID = "app-registration";

  private final RegisteredClient portalClient = client("internal-portal", "portal");
  private final RegisteredClient appClient = client(APP_CLIENT_REGISTRATION_ID, APP_CLIENT_ID);
  private final RegisteredClientRepository delegate = mock(RegisteredClientRepository.class);
  private final BuiltInRegisteredClientRepository repository =
      new BuiltInRegisteredClientRepository(List.of(portalClient), delegate);

  @Test
  void findByClientIdReturnsBuiltInClientWithoutConsultingTheDelegate() {
    RegisteredClient result = repository.findByClientId("portal");

    assertThat(result).isSameAs(portalClient);
    verifyNoInteractions(delegate);
  }

  @Test
  void findByClientIdFallsBackToTheDelegate() {
    when(delegate.findByClientId(APP_CLIENT_ID)).thenReturn(appClient);

    RegisteredClient result = repository.findByClientId(APP_CLIENT_ID);

    assertThat(result).isSameAs(appClient);
  }

  @Test
  void findByIdReturnsBuiltInClientWithoutConsultingTheDelegate() {
    RegisteredClient result = repository.findById("internal-portal");

    assertThat(result).isSameAs(portalClient);
    verifyNoInteractions(delegate);
  }

  @Test
  void findByIdFallsBackToTheDelegate() {
    when(delegate.findById(APP_CLIENT_REGISTRATION_ID)).thenReturn(appClient);

    RegisteredClient result = repository.findById(APP_CLIENT_REGISTRATION_ID);

    assertThat(result).isSameAs(appClient);
  }

  private static RegisteredClient client(String id, String clientId) {
    return RegisteredClient.withId(id)
        .clientId(clientId)
        .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .redirectUri("https://id.example.com/login/oauth2/code/" + clientId)
        .build();
  }
}
