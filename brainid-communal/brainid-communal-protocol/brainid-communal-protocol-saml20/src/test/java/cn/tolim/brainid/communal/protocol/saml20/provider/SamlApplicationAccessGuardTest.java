package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessResult;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SamlApplicationAccessGuardTest {

    private ApplicationAccessService accessService;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        accessService = mock(ApplicationAccessService.class);
        request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void disabledEnforcementAllowsWithoutCallingService() {
        SamlApplicationAccessGuard guard = new SamlApplicationAccessGuard(accessService, false);

        assertThat(guard.isAllowed("app-1")).isTrue();
        verify(accessService, never()).check(anyString(), anyString(),
                anyString(), anyBoolean());
    }

    @Test
    void missingPrincipalIsRejectedWithoutCallingService() {
        SamlApplicationAccessGuard guard = new SamlApplicationAccessGuard(accessService, true);

        assertThat(guard.isAllowed("app-1")).isFalse();
        verify(accessService, never()).check(anyString(), anyString(),
                anyString(), anyBoolean());
    }

    @Test
    void authenticatedPrincipalIsPassedToAccessService() {
        authenticate();
        when(accessService.check("inst-1", "app-1", "user-1", true))
                .thenReturn(new ApplicationAccessResult(true, null, application()));
        SamlApplicationAccessGuard guard = new SamlApplicationAccessGuard(accessService, true);

        assertThat(guard.isAllowed("app-1")).isTrue();
        verify(accessService).check("inst-1", "app-1", "user-1", true);
    }

    @Test
    void deniedAccessAndServiceFailuresAreNotSwallowed() {
        authenticate();
        when(accessService.check("inst-1", "app-1", "user-1", true))
                .thenReturn(new ApplicationAccessResult(
                        false, DecisionReason.APP_ACCESS_DENIED, application()));
        SamlApplicationAccessGuard guard = new SamlApplicationAccessGuard(accessService, true);

        assertThat(guard.isAllowed("app-1")).isFalse();

        IllegalStateException failure = new IllegalStateException("database down");
        when(accessService.check("inst-1", "app-1", "user-1", true))
                .thenThrow(failure);
        assertThatThrownBy(() -> guard.isAllowed("app-1"))
                .isSameAs(failure);
    }

    private void authenticate() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        SignPrincipal principal = new SignPrincipal(user);
        principal.setRoleAdministrators(true);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, "n/a", List.of());
        request.getSession(true).setAttribute(WebConstants.AUTHENTICATION, authentication);
    }

    private static AuthorizationApplication application() {
        return new AuthorizationApplication(
                "app-1", "Portal", "inst-1",
                AccessMode.RESTRICTED, DataDefault.NONE, 1);
    }
}
