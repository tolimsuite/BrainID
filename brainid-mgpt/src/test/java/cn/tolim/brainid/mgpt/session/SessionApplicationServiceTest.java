package cn.tolim.brainid.mgpt.session;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyProvider;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.history.service.HistoryLoginService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SessionApplicationServiceTest {

    private HistoryLoginService historyLoginService;
    private SessionManager sessionManager;
    private SessionApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        historyLoginService = mock(HistoryLoginService.class);
        sessionManager = mock(SessionManager.class);
        service = new SessionApplicationService(
                historyLoginService,
                sessionManager,
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()),
                mock(SessionPolicyProvider.class));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        currentUser.setSessionId("admin-session");
    }

    @Test
    void crossTenantSessionTerminationIsRejected() {
        when(historyLoginService.findOne(anyString(), any(Object[].class),
                any(int[].class))).thenReturn(null);

        assertThatThrownBy(() -> service.terminate("target-session", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Session was not found");

        ArgumentCaptor<String> condition = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> arguments = ArgumentCaptor.forClass(Object[].class);
        verify(historyLoginService).findOne(condition.capture(), arguments.capture(),
                any(int[].class));
        assertThat(condition.getValue()).isEqualTo("sessionid = ? and instid = ?");
        assertThat(arguments.getValue()).containsExactly("target-session", "inst-1");
        verify(sessionManager, never()).terminate(anyString(), anyString(), anyString());
    }

    @Test
    void currentSessionIsSkippedByExactMatch() {
        service.terminate("admin-session", currentUser);

        verify(historyLoginService, never()).findOne(anyString(), any(Object[].class),
                any(int[].class));
        verify(sessionManager, never()).terminate(anyString(), anyString(), anyString());
    }

    @Test
    void partiallyMatchingSessionIdIsTerminatedInsteadOfSkipped() {
        HistoryLogin target = new HistoryLogin();
        target.setSessionId("admin");
        target.setUserId("other-user");
        target.setUsername("other");
        when(historyLoginService.findOne(anyString(), any(Object[].class),
                any(int[].class))).thenReturn(target);

        service.terminate("admin", currentUser);

        verify(sessionManager).terminate("admin", "other-user", "other");
    }

    @Test
    void terminationUsesTargetSessionOwnerAndTenant() {
        HistoryLogin target = new HistoryLogin();
        target.setSessionId("target-session");
        target.setUserId("target-user");
        target.setUsername("target");
        when(historyLoginService.findOne(anyString(), any(Object[].class),
                any(int[].class))).thenReturn(target);

        service.terminate("target-session", currentUser);

        verify(sessionManager).terminate(
                "target-session", "target-user", "target");
    }
}
