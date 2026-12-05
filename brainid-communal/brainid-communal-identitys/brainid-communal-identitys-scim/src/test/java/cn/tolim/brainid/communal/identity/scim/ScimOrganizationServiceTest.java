package cn.tolim.brainid.communal.identity.scim;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScimOrganizationServiceTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final OrganizationsService organizationsService = mock(OrganizationsService.class);
    private final ScimOrganizationService service =
            new ScimOrganizationService(organizationsService);

    @Test
    void rejectsOrganizationsFromAnotherTenant() {
        when(organizationsService.get("org-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("inst-1", "org-1"))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_ORGANIZATION_NOT_FOUND"));
    }

    @Test
    void rejectsPatchesWithAParentOutsideTheTenant() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "ROOT"));
        when(organizationsService.get("org-9", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.patch("inst-1", "org-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"replace","path":"parentId","value":"org-9"}]}
                """)))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_ORGANIZATION_PARENT_NOT_FOUND"));
        verify(organizationsService, never()).update(any(Organizations.class));
    }

    @Test
    void rejectsPatchesThatMoveAnOrganizationUnderItsDescendant() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "ROOT/A"));
        when(organizationsService.get("org-2", "inst-1"))
                .thenReturn(organization("org-2", "ROOT/A/B"));

        assertThatThrownBy(() -> service.patch("inst-1", "org-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"replace","path":"parentId","value":"org-2"}]}
                """)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_ORGANIZATION_PARENT_CYCLE"));
        verify(organizationsService, never()).update(any(Organizations.class));
    }

    @Test
    void recomputesHierarchyPathsWhenTheParentChanges() {
        Organizations existing = organization("org-1", "ROOT/A");
        existing.setOrgCode("A");
        existing.setOrgName("Alpha");
        existing.setNamePath("Root/Alpha");
        existing.setLevel(2);
        Organizations parent = organization("org-2", "ROOT/B");
        parent.setOrgCode("B");
        parent.setOrgName("Beta");
        parent.setNamePath("Root/Beta");
        parent.setLevel(2);
        when(organizationsService.get("org-1", "inst-1")).thenReturn(existing);
        when(organizationsService.get("org-2", "inst-1")).thenReturn(parent);
        when(organizationsService.update(any(Organizations.class))).thenReturn(true);

        service.patch("inst-1", "org-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[
                   {"op":"replace","path":"name","value":"Alpha2"},
                   {"op":"replace","path":"parentId","value":"org-2"}]}
                """));

        ArgumentCaptor<Organizations> captured = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationsService).update(captured.capture());
        Organizations update = captured.getValue();
        assertThat(update.getOrgName()).isEqualTo("Alpha2");
        assertThat(update.getParentId()).isEqualTo("org-2");
        assertThat(update.getParentCode()).isEqualTo("B");
        assertThat(update.getParentName()).isEqualTo("Beta");
        assertThat(update.getCodePath()).isEqualTo("ROOT/B/A");
        assertThat(update.getNamePath()).isEqualTo("Root/Beta/Alpha2");
        assertThat(update.getLevel()).isEqualTo(3);
    }

    @Test
    void clearsTheParentWhenThePatchRemovesIt() {
        Organizations existing = organization("org-1", "ROOT/P/A");
        existing.setOrgCode("A");
        existing.setOrgName("Alpha");
        existing.setParentId("parent-1");
        existing.setNamePath("Root/Parent/Alpha");
        existing.setLevel(3);
        when(organizationsService.get("org-1", "inst-1")).thenReturn(existing);
        when(organizationsService.update(any(Organizations.class))).thenReturn(true);

        service.patch("inst-1", "org-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"remove","path":"parentId"}]}
                """));

        ArgumentCaptor<Organizations> captured = ArgumentCaptor.forClass(Organizations.class);
        verify(organizationsService).update(captured.capture());
        Organizations update = captured.getValue();
        assertThat(update.getParentId()).isEqualTo(Organizations.ROOT_ORG_ID);
        assertThat(update.getParentCode()).isEmpty();
        assertThat(update.getCodePath()).isEqualTo("A");
        assertThat(update.getLevel()).isEqualTo(1);
    }

    @Test
    void rejectsUnsupportedStatusValues() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "ROOT"));

        assertThatThrownBy(() -> service.patch("inst-1", "org-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"replace","path":"status","value":7}]}
                """)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_ORGANIZATION_STATUS_INVALID"));
        verify(organizationsService, never()).update(any(Organizations.class));
    }

    @Test
    void deletesOrganizationsWithinTheAuthenticatedTenant() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "ROOT"));
        when(organizationsService.delete("org-1", "inst-1")).thenReturn(true);

        service.delete("inst-1", "org-1");

        verify(organizationsService).delete("org-1", "inst-1");
    }

    private static ScimPatch patch(String json) {
        return MAPPER.readValue(json, ScimPatch.class);
    }

    private static Organizations organization(String id, String codePath) {
        Organizations organization = new Organizations();
        organization.setId(id);
        organization.setInstId("inst-1");
        organization.setOrgName(id);
        organization.setCodePath(codePath);
        organization.setStatus(1);
        return organization;
    }
}