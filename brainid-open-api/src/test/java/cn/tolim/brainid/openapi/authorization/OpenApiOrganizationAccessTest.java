package cn.tolim.brainid.openapi.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OpenApiOrganizationAccessTest {

  private final OrganizationRepository organizationRepository =
      mock(OrganizationRepository.class);
  private final OpenApiOrganizationAccess access =
      new OpenApiOrganizationAccess(organizationRepository);

  @Test
  void expandsAllowedOrganizationSubtreeByPath() {
    when(organizationRepository.findAll())
        .thenReturn(
            List.of(
                organization("org-1", "/root/org-1"),
                organization("org-2", "/root/org-1/org-2"),
                organization("org-3", "/root/org-1/org-2/org-3"),
                organization("other", "/root/other")));

    assertThat(access.allowedOrganizationIds("client-1", Set.of("org-1")))
        .containsExactlyInAnyOrder("org-1", "org-2", "org-3");
  }

  private static OrganizationEntity organization(String id, String path) {
    OrganizationEntity organization = new OrganizationEntity();
    organization.setId(id);
    organization.setPath(path);
    return organization;
  }
}
