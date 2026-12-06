package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicket;
import cn.tolim.brainid.communal.data.idm.impersonation.ImpersonationTicketStore;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserImpersonationApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private UserInfoService userInfoService;
    private ConsoleScopeGuard scopeGuard;
    private ImpersonationTicketStore ticketStore;
    private AuditEventPublisher auditEventPublisher;
    private UserImpersonationApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        userInfoService = mock(UserInfoService.class);
        scopeGuard = mock(ConsoleScopeGuard.class);
        ticketStore = mock(ImpersonationTicketStore.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new UserImpersonationApplicationService(userInfoService, scopeGuard,
                ticketStore, auditEventPublisher, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(true);
    }

    @Test
    void issueStoresShortLivedTicketWithActorTargetAndReason() {
        when(userInfoService.get("user-1", "inst-1"))
                .thenReturn(user("user-1", ConstsStatus.ACTIVE));

        ImpersonationTicketView view = service.impersonate("user-1",
                new ImpersonationRequest("support case 42", 30), currentUser);

        ArgumentCaptor<ImpersonationTicket> captor =
                ArgumentCaptor.forClass(ImpersonationTicket.class);
        verify(ticketStore).save(captor.capture(), eq(30));
        ImpersonationTicket ticket = captor.getValue();
        assertThat(ticket.actorId()).isEqualTo("admin-1");
        assertThat(ticket.actorName()).isEqualTo("admin");
        assertThat(ticket.targetId()).isEqualTo("user-1");
        assertThat(ticket.instId()).isEqualTo("inst-1");
        assertThat(ticket.reason()).isEqualTo("support case 42");
        assertThat(ticket.issuedAt()).isEqualTo(NOW.toEpochMilli());
        assertThat(ticket.expiresAt()).isEqualTo(NOW.toEpochMilli() + 30_000L);
        assertThat(view.ticket()).isEqualTo(ticket.ticketId());
        assertThat(view.expiresInSeconds()).isEqualTo(30);
        verify(auditEventPublisher).publish(eq("inst-1"), any(), eq("admin-1"), eq("admin"),
                eq("USER_IMPERSONATION_TICKET_ISSUED"), eq("user"), eq("user-1"), any());
    }

    @Test
    void issueUsesDefaultTtlWhenNoneRequested() {
        when(userInfoService.get("user-1", "inst-1"))
                .thenReturn(user("user-1", ConstsStatus.ACTIVE));

        ImpersonationTicketView view = service.impersonate("user-1",
                new ImpersonationRequest("support case 42", null), currentUser);

        assertThat(view.expiresInSeconds()).isEqualTo(60);
        verify(ticketStore).save(any(), eq(60));
    }

    @Test
    void issueRejectsNonInstanceAdministrators() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);

        assertThatThrownBy(() -> service.impersonate("user-1",
                new ImpersonationRequest("support case 42", null), currentUser))
                .isInstanceOf(NotFoundException.class);
        verify(ticketStore, never()).save(any(), eq(60));
    }

    @Test
    void issueRejectsInactiveTarget() {
        when(userInfoService.get("user-1", "inst-1"))
                .thenReturn(user("user-1", ConstsStatus.INACTIVE));

        assertThatThrownBy(() -> service.impersonate("user-1",
                new ImpersonationRequest("support case 42", null), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void issueRejectsSelfImpersonation() {
        when(userInfoService.get("admin-1", "inst-1"))
                .thenReturn(user("admin-1", ConstsStatus.ACTIVE));

        assertThatThrownBy(() -> service.impersonate("admin-1",
                new ImpersonationRequest("support case 42", null), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("themselves");
    }

    private static UserInfo user(String id, int status) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername(id);
        user.setInstId("inst-1");
        user.setStatus(status);
        return user;
    }
}