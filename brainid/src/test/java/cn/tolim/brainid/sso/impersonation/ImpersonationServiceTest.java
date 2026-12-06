package cn.tolim.brainid.sso.impersonation;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsRoles;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicket;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicketStore;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImpersonationServiceTest {

    private ImpersonationTicketStore ticketStore;
    private UserInfoService userInfoService;
    private SessionManager sessionManager;
    private AbstractAuthenticationRealm authenticationRealm;
    private AuthTokenService authTokenService;
    private AuthJwkConfig authJwkConfig;
    private AuditEventPublisher auditEventPublisher;
    private ImpersonationService service;

    @BeforeEach
    void setUp() {
        ticketStore = mock(ImpersonationTicketStore.class);
        userInfoService = mock(UserInfoService.class);
        sessionManager = mock(SessionManager.class);
        authenticationRealm = mock(AbstractAuthenticationRealm.class);
        authTokenService = mock(AuthTokenService.class);
        authJwkConfig = mock(AuthJwkConfig.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new ImpersonationService(ticketStore, userInfoService, sessionManager,
                authenticationRealm, authTokenService, authJwkConfig, auditEventPublisher);
    }

    @Test
    void consumeCreatesTargetSessionWithoutRefreshToken() {
        when(ticketStore.consume("ticket-1")).thenReturn(ticket());
        UserInfo target = user(ConstsStatus.ACTIVE);
        when(userInfoService.get("user-1", "inst-1")).thenReturn(target);
        Set<GrantedAuthority> authorities = Set.of(ConstsRoles.ROLE_USER);
        when(authenticationRealm.grantAuthority(target)).thenReturn(authorities);
        when(authenticationRealm.queryAuthorizedApps(target, false)).thenReturn(Set.of());
        when(authTokenService.genJwt(any(Authentication.class))).thenReturn("access-token");
        when(authJwkConfig.getExpires()).thenReturn(1800);

        ImpersonationViews.Consumption consumption = service.consume("ticket-1");

        ArgumentCaptor<Session> session = ArgumentCaptor.forClass(Session.class);
        verify(sessionManager).create(anyString(), session.capture());
        SignPrincipal principal = (SignPrincipal) session.getValue()
                .getAuthentication().getPrincipal();
        assertThat(principal.getUserId()).isEqualTo("user-1");
        assertThat(principal.getSessionId()).isEqualTo(session.getValue().getId());
        assertThat(consumption.token()).isEqualTo("access-token");
        assertThat(consumption.expiresIn()).isEqualTo(1800);
        assertThat(consumption.targetUserId()).isEqualTo("user-1");
        assertThat(consumption.actorId()).isEqualTo("admin-1");
        assertThat(consumption.reason()).isEqualTo("support case 42");
        verify(auditEventPublisher).publish(eq("inst-1"), eq("org-1"), eq("admin-1"),
                eq("admin"), eq("USER_IMPERSONATION_STARTED"), eq("user"), eq("user-1"),
                any());
    }

    @Test
    void ticketIsConsumedExactlyOnce() {
        when(ticketStore.consume("ticket-1")).thenReturn(ticket(), (ImpersonationTicket) null);
        UserInfo target = user(ConstsStatus.ACTIVE);
        when(userInfoService.get("user-1", "inst-1")).thenReturn(target);
        when(authenticationRealm.grantAuthority(target)).thenReturn(Set.of());
        when(authenticationRealm.queryAuthorizedApps(target, false)).thenReturn(Set.of());
        when(authTokenService.genJwt(any(Authentication.class))).thenReturn("access-token");

        service.consume("ticket-1");

        assertThatThrownBy(() -> service.consume("ticket-1"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("invalid or expired");
        verify(sessionManager).create(anyString(), any(Session.class));
    }

    @Test
    void consumeRejectsUnknownTicket() {
        when(ticketStore.consume("missing")).thenReturn(null);

        assertThatThrownBy(() -> service.consume("missing"))
                .isInstanceOf(UnauthorizedException.class);
        verify(sessionManager, never()).create(anyString(), any(Session.class));
    }

    @Test
    void consumeRejectsInactiveTarget() {
        when(ticketStore.consume("ticket-1")).thenReturn(ticket());
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user(ConstsStatus.DISABLED));

        assertThatThrownBy(() -> service.consume("ticket-1"))
                .isInstanceOf(UnauthorizedException.class);
        verify(sessionManager, never()).create(anyString(), any(Session.class));
    }

    @Test
    void consumeRejectsTargetFromAnotherTenant() {
        when(ticketStore.consume("ticket-1")).thenReturn(ticket());
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.consume("ticket-1"))
                .isInstanceOf(UnauthorizedException.class);
    }

    private static ImpersonationTicket ticket() {
        return new ImpersonationTicket("ticket-1", "admin-1", "admin", "user-1", "inst-1",
                "support case 42", 0L, 60_000L);
    }

    private static UserInfo user(int status) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setInstId("inst-1");
        user.setOrgId("org-1");
        user.setStatus(status);
        return user;
    }
}