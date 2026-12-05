package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.organization.OrganizationCommandService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OpenApiOrganizationServiceTest {

    private final OrganizationsService organizationsService = mock(OrganizationsService.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final OrganizationCommandService organizationCommandService =
            mock(OrganizationCommandService.class);
    private final ActorResolver actorResolver = mock(ActorResolver.class);
    private final OpenApiOrganizationService service = new OpenApiOrganizationService(
            organizationsService, jdbcTemplate, organizationCommandService, actorResolver);

    @Test
    void rejectsOrganizationsFromAnotherTenant() {
        when(organizationsService.get("org-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("inst-1", "org-1"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("org-1");
    }

    @Test
    void rejectsUpdatesThatWouldMoveAnOrganizationUnderItself() {
        Organizations existing = organization("org-1", "ROOT/A");
        when(organizationsService.get("org-1", "inst-1")).thenReturn(existing);

        assertThatThrownBy(() -> service.update("inst-1", "org-1",
                new OrganizationUpdateRequest(null, null, "org-1")))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ORGANIZATION_PARENT_SELF"));
        verifyNoInteractions(organizationCommandService);
    }

    @Test
    void rejectsUpdatesThatWouldMoveAnOrganizationUnderItsDescendant() {
        Organizations existing = organization("org-1", "ROOT/A");
        Organizations descendant = organization("org-2", "ROOT/A/B");
        when(organizationsService.get("org-1", "inst-1")).thenReturn(existing);
        when(organizationsService.get("org-2", "inst-1")).thenReturn(descendant);

        assertThatThrownBy(() -> service.update("inst-1", "org-1",
                new OrganizationUpdateRequest(null, null, "org-2")))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ORGANIZATION_PARENT_CYCLE"));
        verifyNoInteractions(organizationCommandService);
    }

    @Test
    void rejectsUpdatesWithAParentThatDoesNotExistInTheTenant() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "ROOT/A"));
        when(organizationsService.get("org-9", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.update("inst-1", "org-1",
                new OrganizationUpdateRequest(null, null, "org-9")))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ORGANIZATION_PARENT_NOT_FOUND"));
        verifyNoInteractions(organizationCommandService);
    }

    @Test
    void recomputesHierarchyPathsWhenTheNameChanges() {
        Organizations existing = organization("org-1", "ROOT/P/A");
        existing.setParentId("parent-1");
        existing.setOrgCode("A");
        existing.setOrgName("Alpha");
        existing.setNamePath("Root/Parent/Alpha");
        existing.setLevel(3);
        Organizations parent = organization("parent-1", "ROOT/P");
        parent.setOrgName("Parent");
        parent.setNamePath("Root/Parent");
        parent.setLevel(2);
        when(organizationsService.get("org-1", "inst-1")).thenReturn(existing);
        when(organizationsService.get("parent-1", "inst-1")).thenReturn(parent);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);

        service.update("inst-1", "org-1",
                new OrganizationUpdateRequest("Beta", null, null));

        ArgumentCaptor<Organizations> captured = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationCommandService).update(eq("inst-1"), eq(existing),
                captured.capture(), eq(Actor.SYSTEM));
        Organizations change = captured.getValue();
        assertThat(change.getCodePath()).isEqualTo("ROOT/P/A");
        assertThat(change.getNamePath()).isEqualTo("Root/Parent/Beta");
        assertThat(change.getLevel()).isEqualTo(3);
    }

    @Test
    void createsOrganizationsThroughTheCommandService() {
        Organizations parent = organization("1", "ROOT");
        parent.setOrgName("Root");
        parent.setNamePath("Root");
        parent.setLevel(1);
        when(organizationsService.get(any(), eq("inst-1")))
                .thenAnswer(invocation -> organization(invocation.getArgument(0), "ROOT/NEW"));
        when(organizationsService.get("1", "inst-1")).thenReturn(parent);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);

        service.create("inst-1", new OrganizationCreateRequest("New", null, null));

        ArgumentCaptor<Organizations> captured = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationCommandService).create(eq("inst-1"), captured.capture(),
                eq(Actor.SYSTEM));
        Organizations created = captured.getValue();
        assertThat(created.getOrgName()).isEqualTo("New");
        assertThat(created.getOrgCode()).isEqualTo(created.getId());
        assertThat(created.getParentId()).isEqualTo("1");
        assertThat(created.getCodePath()).isEqualTo("ROOT/" + created.getId());
        assertThat(created.getLevel()).isEqualTo(2);
    }

    private static Organizations organization(String id, String codePath) {
        Organizations organization = new Organizations();
        organization.setId(id);
        organization.setInstId("inst-1");
        organization.setCodePath(codePath);
        return organization;
    }
}