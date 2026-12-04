package cn.tolim.brainid.communal.data.organization;

import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.data.support.AbstractPostgresDataIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class OrganizationsPartitionIntegrationTest extends AbstractPostgresDataIntegrationTest {

    private static final String INST_ID = "inst-org-it";
    private static final String OTHER_INST_ID = "inst-org-other";

    @Autowired
    private OrganizationsService organizationsService;

    @Autowired
    private GroupMemberService groupMemberService;

    @Test
    void supportsPartitionedReadUpdateDeleteAndParentLookup() {
        Organizations parent = organization(
                "org-parent-it", null, "/inst-org-it/org-parent-it/");
        Organizations child = organization(
                "org-child-it", "org-parent-it",
                "/inst-org-it/org-parent-it/org-child-it/");
        assertThat(organizationsService.insert(parent)).isTrue();
        assertThat(organizationsService.insert(child)).isTrue();

        assertThat(organizationsService.get("org-parent-it", INST_ID)).isNotNull();
        Organizations loadedChild = organizationsService.get("org-child-it", INST_ID);
        assertThat(loadedChild).isNotNull();
        assertThat(loadedChild.getParentId()).isEqualTo("org-parent-it");
        assertThat(organizationsService.get("org-parent-it", OTHER_INST_ID)).isNull();

        loadedChild.setParentName("Renamed parent");
        assertThat(organizationsService.update(loadedChild, INST_ID)).isTrue();
        assertThat(organizationsService.get("org-child-it", INST_ID).getParentName())
                .isEqualTo("Renamed parent");

        loadedChild.setParentName("Cross tenant update");
        assertThat(organizationsService.update(loadedChild, OTHER_INST_ID)).isFalse();
        assertThat(organizationsService.get("org-child-it", INST_ID).getParentName())
                .isEqualTo("Renamed parent");

        assertThat(organizationsService.delete("org-child-it", OTHER_INST_ID)).isFalse();
        assertThat(organizationsService.get("org-child-it", INST_ID)).isNotNull();
        assertThat(organizationsService.delete("org-child-it", INST_ID)).isTrue();
        assertThat(organizationsService.get("org-child-it", INST_ID)).isNull();
        assertThat(organizationsService.delete("org-parent-it", INST_ID)).isTrue();
    }

    @Test
    void groupMemberResolvesPartitionWithoutShadowedAnnotationLoss() {
        GroupMember member = new GroupMember();
        member.setId("gm-partition-it");
        member.setGroupId("group-it");
        member.setMemberId("user-it");
        member.setType("USER");
        member.setInstId(INST_ID);
        assertThat(groupMemberService.insert(member)).isTrue();

        GroupMember loaded = groupMemberService.get("gm-partition-it", INST_ID);
        assertThat(loaded).isNotNull();
        assertThat(loaded.getInstId()).isEqualTo(INST_ID);
        assertThat(groupMemberService.get("gm-partition-it", OTHER_INST_ID)).isNull();
        assertThat(groupMemberService.delete("gm-partition-it", OTHER_INST_ID)).isFalse();
        assertThat(groupMemberService.delete("gm-partition-it", INST_ID)).isTrue();
    }

    private static Organizations organization(String id, String parentId, String codePath) {
        Organizations organization = new Organizations();
        organization.setId(id);
        organization.setOrgName("Org " + id);
        organization.setParentId(parentId);
        organization.setCodePath(codePath);
        organization.setStatus(1);
        organization.setInstId(INST_ID);
        return organization;
    }
}
