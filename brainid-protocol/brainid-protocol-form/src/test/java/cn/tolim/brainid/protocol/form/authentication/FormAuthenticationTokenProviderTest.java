package cn.tolim.brainid.protocol.form.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptContextHelp;
import cn.tolim.brainid.protocol.core.LoginAccount;
import cn.tolim.brainid.protocol.form.FormAuthorizationService;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.security.core.Authentication;

class FormAuthenticationTokenProviderTest {

  private final FormAuthorizationService authorizationService =
      mock(FormAuthorizationService.class);
  private final FormAuthenticationTokenProvider provider =
      new FormAuthenticationTokenProvider(authorizationService);

  @Test
  void authenticatesAuthenticatedPrincipalWithDefaultAccount() {
    FormProtocolConfig config = formConfig();
    Authentication principal = mock(Authentication.class);
    when(principal.isAuthenticated()).thenReturn(true);
    UserDetails user = mock(UserDetails.class);
    when(principal.getPrincipal()).thenReturn(user);
    FormRequestAuthenticationToken requestToken =
        new FormRequestAuthenticationToken(principal, config);
    when(authorizationService.getDefaultLoginAccount(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(user)))
        .thenReturn(LoginAccount.builder().username("account").password("encrypted").build());

    Authentication result;
    try (MockedStatic<EncryptContextHelp> encryptContextHelp =
        mockStatic(EncryptContextHelp.class)) {
      encryptContextHelp.when(() -> EncryptContextHelp.decrypt("encrypted")).thenReturn("secret");
      result = provider.authenticate(requestToken);
    }

    assertThat(result).isInstanceOf(FormAuthenticationToken.class);
    FormAuthenticationToken token = (FormAuthenticationToken) result;
    assertThat(token.getConfig()).isSameAs(config);
    assertThat(token.getAccountUsername()).isEqualTo("account");
    assertThat(token.getAccountCredential()).isEqualTo("secret");
    verify(authorizationService)
        .getDefaultLoginAccount(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(user));
  }

  @Test
  void leavesUnauthenticatedPrincipalForNextProvider() {
    FormProtocolConfig config = formConfig();
    Authentication principal = mock(Authentication.class);
    when(principal.isAuthenticated()).thenReturn(false);
    FormRequestAuthenticationToken requestToken =
        new FormRequestAuthenticationToken(principal, config);

    Authentication result = provider.authenticate(requestToken);

    assertThat(result).isSameAs(requestToken);
    verifyNoInteractions(authorizationService);
  }

  @Test
  void supportsOnlyFormRequestAuthenticationToken() {
    assertThat(provider.supports(FormRequestAuthenticationToken.class)).isTrue();
    assertThat(provider.supports(FormAuthenticationToken.class)).isFalse();
  }

  private FormProtocolConfig formConfig() {
    return FormProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("form")
        .build();
  }
}
