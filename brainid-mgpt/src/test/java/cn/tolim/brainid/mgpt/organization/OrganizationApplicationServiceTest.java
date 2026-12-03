package cn.tolim.brainid.mgpt.organization;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrganizationApplicationServiceTest {

    private OrganizationsService organizationsService;
    private OrganizationApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        organizationsService = mock(OrganizationsService.class);
        service = new OrganizationApplicationService(
                organizationsService,
                mock(HistorySystemLogsService.class),
                mock(cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void crossTenantOrganizationReadIsRejected() {
        when(organizationsService.get("org-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("org-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Organization was not found");
    }

    @Test
    void crossTenantOrganizationDeleteIsRejectedBeforeMutation() {
        when(organizationsService.get("org-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.delete(List.of("org-1"), currentUser))
                .isInstanceOf(NotFoundException.class);
        verify(organizationsService, never()).deleteBatch(
                org.mockito.ArgumentMatchers.anyList(),
                org.mockito.ArgumentMatchers.anyString());
    }
}
