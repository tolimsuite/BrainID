package cn.tolim.brainid.mgpt.login;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.CongressAudience;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.config.LoginConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LoginApplicationServiceTest {

    private AuthTokenService authTokenService;
    private ApplicationConfig applicationConfig;
    private LoginConfig loginConfig;
    private AbstractAuthenticationProvider authenticationProvider;
    private LoginApplicationService service;

    @BeforeEach
    void setUp() {
        authTokenService = mock(AuthTokenService.class);
        applicationConfig = mock(ApplicationConfig.class);
        loginConfig = new LoginConfig();
        authenticationProvider = mock(AbstractAuthenticationProvider.class);
        when(applicationConfig.getLoginConfig()).thenReturn(loginConfig);
        service = new LoginApplicationService(
                authTokenService,
                applicationConfig,
                authenticationProvider,
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()));
    }

    @Test
    void publicLoginRejectsTrustedAuthenticationType() {
        loginConfig.setMfa(false);
        when(authTokenService.validateJwtToken("state-token")).thenReturn(true);

        ApiEnvelope<LoginViews.AuthToken> result = service.signIn(
                loginRequest("alice", "secret", "state-token", "trusted"));

        assertThat(result.code()).isEqualTo(ApiEnvelope.FAIL);
        assertThat(result.message()).contains("not allowed");
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void loginWithoutStateIsRejectedBeforeAuthentication() {
        loginConfig.setMfa(false);
        when(authTokenService.validateJwtToken(null)).thenReturn(false);

        ApiEnvelope<LoginViews.AuthToken> result = service.signIn(
                loginRequest("alice", "secret", null, "normal"));

        assertThat(result.code()).isEqualTo(ApiEnvelope.FAIL);
        assertThat(result.message()).contains("Invalid login state");
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void mfaEndpointFailsClosedWhenMfaIsNotImplemented() {
        loginConfig.setMfa(true);

        assertThatThrownBy(() -> service.mfa(loginRequest("alice", "secret",
                "state-token", "normal")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> {
                    ResponseStatusException statusException =
                            (ResponseStatusException) exception;
                    assertThat(statusException.getStatusCode())
                            .isEqualTo(HttpStatus.NOT_IMPLEMENTED);
                    assertThat(statusException.getReason()).isEqualTo("MFA_NOT_ENABLED");
                });
    }

    @Test
    void normalLoginStillSucceedsAfterSecurityChecks() {
        loginConfig.setMfa(false);
        when(authTokenService.validateJwtToken("state-token")).thenReturn(true);
        Authentication authentication = mock(Authentication.class);
        when(authenticationProvider.authenticate(any())).thenReturn(authentication);
        when(authTokenService.genAuthJwt(authentication)).thenReturn(
                new AuthJwt("ticket-1", "Bearer", "access-token",
                        "refresh-token", 1800, "false", "user-1",
                        "alice", "alice", "Alice", "alice@example.test",
                        "inst-1", "BrainID", 0,
                        List.of("ROLE_ADMINISTRATORS")));

        ApiEnvelope<LoginViews.AuthToken> result = service.signIn(
                loginRequest("alice", "secret", "state-token", "normal"));

        assertThat(result.code()).isEqualTo(ApiEnvelope.SUCCESS);
        assertThat(result.data().token()).isEqualTo("access-token");
        verify(authenticationProvider).authenticate(any());
    }

    @Test
    void congressLoginRejectsUnknownTicket() {
        when(authTokenService.consumeCongress("expired", CongressAudience.MANAGEMENT))
                .thenReturn(null);

        ApiEnvelope<LoginViews.AuthToken> result = service.congress("expired");

        assertThat(result.code()).isEqualTo(ApiEnvelope.FAIL);
        assertThat(result.message()).contains("invalid or expired");
    }

    @Test
    void congressLoginRejectsNonAdministrator() {
        when(authTokenService.consumeCongress("ticket-1", CongressAudience.MANAGEMENT))
                .thenReturn(
                        new AuthJwt("ticket-1", "Bearer", "access-token",
                                "refresh-token", 1800, "false", "user-1",
                                "alice", "alice", "Alice", "alice@example.test",
                                "inst-1", "BrainID", 0,
                                List.of("ROLE_USER")));

        ApiEnvelope<LoginViews.AuthToken> result = service.congress("ticket-1");

        assertThat(result.code()).isEqualTo(ApiEnvelope.FAIL);
        assertThat(result.message()).contains("Administrator");
    }

    @Test
    void congressLoginReturnsTokenForAdministrator() {
        when(authTokenService.consumeCongress("ticket-1", CongressAudience.MANAGEMENT))
                .thenReturn(
                        new AuthJwt("ticket-1", "Bearer", "access-token",
                                "refresh-token", 1800, "false", "user-1",
                                "alice", "alice", "Alice", "alice@example.test",
                                "inst-1", "BrainID", 0,
                                List.of("ROLE_ADMINISTRATORS")));

        ApiEnvelope<LoginViews.AuthToken> result = service.congress("ticket-1");

        assertThat(result.code()).isEqualTo(ApiEnvelope.SUCCESS);
        assertThat(result.data().token()).isEqualTo("access-token");
    }

    @Test
    void portalCongressLoginAllowsNonAdministrator() {
        when(authTokenService.consumeCongress("portal-ticket", CongressAudience.PORTAL))
                .thenReturn(
                        new AuthJwt("portal-ticket", "Bearer", "access-token",
                                "refresh-token", 1800, "false", "user-1",
                                "alice", "alice", "Alice", "alice@example.test",
                                "inst-1", "BrainID", 0,
                                List.of("ROLE_USER")));

        ApiEnvelope<LoginViews.AuthToken> result =
                service.congress("portal-ticket", CongressAudience.PORTAL);

        assertThat(result.code()).isEqualTo(ApiEnvelope.SUCCESS);
        assertThat(result.data().token()).isEqualTo("access-token");
    }

    private static LoginViews.LoginRequest loginRequest(String username,
                                                        String password,
                                                        String state,
                                                        String authType) {
        return new LoginViews.LoginRequest(null, username, password, state,
                null, null, null, authType, null, null, null, null,
                null, null, null, null);
    }
}
