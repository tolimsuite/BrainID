package cn.tolim.brainid.mgpt.organization;

import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.organization.OrganizationCommandService;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.query.Operator;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Set;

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
    private OrganizationCommandService organizationCommandService;
    private ConsoleScopeGuard scopeGuard;
    private OrganizationApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        organizationsService = mock(OrganizationsService.class);
        organizationCommandService = mock(OrganizationCommandService.class);
        scopeGuard = mock(ConsoleScopeGuard.class);
        ActorResolver actorResolver = mock(ActorResolver.class);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);
        service = new OrganizationApplicationService(
                organizationsService,
                mock(HistorySystemLogsService.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()),
                scopeGuard,
                organizationCommandService,
                actorResolver);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(true);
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
        verify(organizationCommandService, never()).delete(any(), anyList(), any());
    }

    @Test
    void createRejectsUnknownParent() {
        when(organizationsService.get("missing", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.create(view("org-1", "missing"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("parent organization was not found");
        verify(organizationCommandService, never()).create(any(), any(), any());
    }

    @Test
    void createAllowsRootParentAndDelegatesTheTargetState() {
        service.create(view("org-1", "0"), currentUser);

        ArgumentCaptor<Organizations> delegated = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationCommandService).create(
                org.mockito.ArgumentMatchers.eq("inst-1"), delegated.capture(),
                org.mockito.ArgumentMatchers.eq(Actor.SYSTEM));
        assertThat(delegated.getValue().getId()).isEqualTo("org-1");
        assertThat(delegated.getValue().getOrgName()).isEqualTo("Org org-1");
        assertThat(delegated.getValue().getInstId()).isEqualTo("inst-1");
    }

    @Test
    void createRejectsSelfParent() {
        assertThatThrownBy(() -> service.create(view("org-1", "org-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be its own parent");
        verify(organizationCommandService, never()).create(any(), any(), any());
    }

    @Test
    void updateRejectsSelfParent() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "parent-0"));

        assertThatThrownBy(() -> service.update(view("org-1", "org-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be its own parent");
        verify(organizationCommandService, never()).update(any(), any(), any(), any());
    }

    @Test
    void updateRejectsUnknownParent() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "parent-0"));
        when(organizationsService.get("missing", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.update(view("org-1", "missing"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("parent organization was not found");
        verify(organizationCommandService, never()).update(any(), any(), any(), any());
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
        verify(organizationCommandService, never()).update(any(), any(), any(), any());
    }

    @Test
    void updateDelegatesTheStoredRowAndTheChange() {
        Organizations existing = organization("org-1", "parent-0");
        when(organizationsService.get("org-1", "inst-1")).thenReturn(existing);

        service.update(view("org-1", "0"), currentUser);

        ArgumentCaptor<Organizations> change = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationCommandService).update(
                org.mockito.ArgumentMatchers.eq("inst-1"),
                org.mockito.ArgumentMatchers.eq(existing), change.capture(),
                org.mockito.ArgumentMatchers.eq(Actor.SYSTEM));
        assertThat(change.getValue().getParentId()).isEqualTo("0");
        assertThat(change.getValue().getInstId()).isEqualTo("inst-1");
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
        verify(organizationCommandService, never()).delete(any(), anyList(), any());
    }

    @Test
    void deleteRejectsTheRootOrganization() {
        when(organizationsService.get(Organizations.ROOT_ORG_ID, "inst-1"))
                .thenReturn(organization(Organizations.ROOT_ORG_ID, "0"));

        assertThatThrownBy(
                () -> service.delete(List.of(Organizations.ROOT_ORG_ID), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("root organization cannot be deleted");
        verify(organizationCommandService, never()).delete(any(), anyList(), any());
    }

    @Test
    void deleteDelegatesTheValidatedIds() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "inst-1"));
        when(organizationsService.query(any(Query.class)))
                .thenReturn(List.of(organization("org-1", "inst-1")));

        service.delete(List.of("org-1"), currentUser);

        verify(organizationCommandService).delete("inst-1", List.of("org-1"), Actor.SYSTEM);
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

    @Test
    void importRejectsAFileWithAWrongExtension() {
        org.springframework.web.multipart.MultipartFile file =
                mock(org.springframework.web.multipart.MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getOriginalFilename()).thenReturn("organizations.csv");

        assertThatThrownBy(() -> service.importOrganizations(
                new OrganizationImportForm(file, null), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EXCEL_FILE_TYPE"));
        verify(organizationCommandService, never())
                .importOrganizations(any(), anyList(), any());
    }

    @Test
    void crossTenantDeleteKeepsTheOrganizationsServiceUntouched() {
        when(organizationsService.get("org-2", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.delete(List.of("org-2"), currentUser))
                .isInstanceOf(NotFoundException.class);
        verify(organizationsService, never()).deleteBatch(anyList(), anyString());
    }

    @Test
    void fetchForAnOrganizationAdministratorQueriesOnlyTheAdministratorOrganizations() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of("org-1"));
        when(organizationsService.query(any(Query.class)))
                .thenReturn(List.of(organization("org-1", "inst-1")));

        PageResult<OrganizationView> page = service.fetch(query(null), currentUser);

        assertThat(page.rows()).extracting(OrganizationView::id).containsExactly("org-1");
        assertThat(page.records()).isEqualTo(1L);
        ArgumentCaptor<Query> scoped = ArgumentCaptor.forClass(Query.class);
        verify(organizationsService).query(scoped.capture());
        assertThat(scoped.getValue().getConditions()).anySatisfy(condition -> {
            assertThat(condition.operator()).isEqualTo(Operator.IN);
            assertThat(condition.values()).containsExactly("org-1");
        });
    }

    @Test
    void queryForAnOrganizationAdministratorRejectsAnotherOrganization() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of("org-1"));

        List<OrganizationView> result = service.query(query("org-2"), currentUser);

        assertThat(result).isEmpty();
        verify(organizationsService, never()).query(any(Query.class));
    }

    @Test
    void fetchForAnInstanceAdministratorKeepsTheUnscopedQuery() {
        when(organizationsService.fetchPageResults(any(Organizations.class)))
                .thenReturn(new JpaPageResults<>(1, 20, 1L,
                        List.of(organization("org-1", "inst-1"))));

        PageResult<OrganizationView> page = service.fetch(query(null), currentUser);

        assertThat(page.rows()).extracting(OrganizationView::id).containsExactly("org-1");
        verify(organizationsService, never()).query(any(Query.class));
    }

    @Test
    void treeForAnOrganizationAdministratorOnlyContainsScopedOrganizations() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of("org-1"));
        when(organizationsService.query(any(Query.class)))
                .thenReturn(List.of(organization("org-1", "inst-1")));

        TreeAttributesView tree = service.tree(currentUser);

        assertThat(tree.nodes()).extracting(TreeNodeView::key).containsExactly("org-1");
        assertThat(tree.rootNode()).isNotNull();
        assertThat(tree.nodeCount()).isEqualTo(1);
    }

    @Test
    void treeForAnOrganizationAdministratorWithoutScopesIsEmpty() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of());

        TreeAttributesView tree = service.tree(currentUser);

        assertThat(tree.nodes()).isEmpty();
        assertThat(tree.rootNode()).isNull();
        verify(organizationsService, never()).query(any(Query.class));
    }

    private static OrganizationQuery query(String id) {
        return new OrganizationQuery(id, null, null, null, null, 1, 20,
                null, null, null, null);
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
                null, null, null, null, 0, null, null, null, null, null, null,
                null, null, 0, null, null, 0, null, null, null, null, null,
                null, null, null);
    }
}
