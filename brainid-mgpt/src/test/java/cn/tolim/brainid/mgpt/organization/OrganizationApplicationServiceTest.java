package cn.tolim.brainid.mgpt.organization;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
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

    @Test
    void createRejectsUnknownParent() {
        when(organizationsService.get("missing", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.create(view("org-1", "missing"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("parent organization was not found");
        verify(organizationsService, never()).insert(any());
    }

    @Test
    void createAllowsRootParent() {
        when(organizationsService.insert(any())).thenReturn(true);

        service.create(view("org-1", "0"), currentUser);

        verify(organizationsService).insert(any());
    }

    @Test
    void createRejectsSelfParent() {
        assertThatThrownBy(() -> service.create(view("org-1", "org-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be its own parent");
        verify(organizationsService, never()).insert(any());
    }

    @Test
    void updateRejectsSelfParent() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "parent-0"));

        assertThatThrownBy(() -> service.update(view("org-1", "org-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be its own parent");
        verify(organizationsService, never()).update(any());
    }

    @Test
    void updateRejectsUnknownParent() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "parent-0"));
        when(organizationsService.get("missing", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.update(view("org-1", "missing"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("parent organization was not found");
        verify(organizationsService, never()).update(any());
    }

    @Test
    void updateRejectsMovingUnderItsOwnDescendant() {
        Organizations existing = organization("org-1", "parent-0");
        existing.setCodePath("/inst-1/org-1/");
        Organizations descendant = organization("org-2", "org-1");
        descendant.setCodePath("/inst-1/org-1/org-2/");
        when(organizationsService.get("org-1", "inst-1")).thenReturn(existing);
        when(organizationsService.get("org-2", "inst-1")).thenReturn(descendant);

        assertThatThrownBy(() -> service.update(view("org-1", "org-2"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be moved under itself");
        verify(organizationsService, never()).update(any());
    }

    @Test
    void deleteRejectsOrganizationWithChildren() {
        Organizations parent = organization("org-1", "inst-1");
        Organizations child = organization("org-2", "org-1");
        when(organizationsService.get("org-1", "inst-1")).thenReturn(parent);
        when(organizationsService.query(any(Query.class)))
                .thenReturn(List.of(parent, child));

        assertThatThrownBy(() -> service.delete(List.of("org-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("still has child organizations");
        verify(organizationsService, never()).deleteBatch(anyList(), anyString());
    }

    @Test
    void treeTreatsDanglingParentAsRoot() {
        Organizations dangling = organization("org-9", "missing-parent");
        when(organizationsService.query(any(Query.class)))
                .thenReturn(List.of(dangling));

        TreeAttributesView tree = service.tree(currentUser);

        assertThat(tree.rootNode()).isNotNull();
        assertThat(tree.rootNode().key()).isEqualTo("org-9");
    }

    private static Organizations organization(String id, String parentId) {
        Organizations organization = new Organizations();
        organization.setId(id);
        organization.setParentId(parentId);
        organization.setInstId("inst-1");
        return organization;
    }

    private static OrganizationView view(String id, String parentId) {
        return new OrganizationView(
                id, null, "Org " + id, null, parentId, null, null, null,
                null, null, 0, null, null, null, null, null, null, null, null,
                null, null, null, null, 0, null, null, 0, null, null, 0,
                null, null, null, null, null, null, null, null);
    }
}
