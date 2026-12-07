package cn.tolim.brainid.mgpt.lifecycle;

import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.lifecycle.Invitation;
import cn.tolim.brainid.communal.data.lifecycle.InvitationService;
import cn.tolim.brainid.communal.data.lifecycle.InvitationStatus;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvitationApplicationServiceTest {

    @Test
    void fetchAddsTheOrganizationNameToInvitationRows() {
        InvitationService invitationService = mock(InvitationService.class);
        OrganizationsService organizationsService = mock(OrganizationsService.class);
        InvitationApplicationService service =
                new InvitationApplicationService(invitationService, organizationsService);
        UserInfo currentUser = new UserInfo();
        currentUser.setInstId("inst-1");
        Invitation invitation = new Invitation(
                "inv-1",
                "inst-1",
                "org-2",
                "alice@example.com",
                "hash",
                InvitationStatus.PENDING,
                Instant.parse("2026-12-10T00:00:00Z"),
                "admin",
                Instant.parse("2026-12-07T00:00:00Z"),
                null);
        when(invitationService.count("inst-1", null, null)).thenReturn(1L);
        when(invitationService.page("inst-1", null, null, 0, 20))
                .thenReturn(List.of(invitation));
        Organizations organization = new Organizations();
        organization.setId("org-2");
        organization.setOrgName("Research");
        when(organizationsService.findByIds(List.of("org-2")))
                .thenReturn(List.of(organization));

        InvitationViews.InvitationPage page =
                service.fetch(null, null, null, null, currentUser);

        assertThat(page.rows()).singleElement()
                .satisfies(row -> {
                    assertThat(row.email()).isEqualTo("alice@example.com");
                    assertThat(row.orgName()).isEqualTo("Research");
                });
    }
}
