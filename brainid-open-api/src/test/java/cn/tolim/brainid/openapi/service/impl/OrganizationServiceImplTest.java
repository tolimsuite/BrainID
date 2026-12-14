package cn.tolim.brainid.openapi.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.converter.OrganizationConverter;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class OrganizationServiceImplTest {

  private final OrganizationConverter organizationConverter = mock(OrganizationConverter.class);
  private final OrganizationRepository organizationRepository =
      mock(OrganizationRepository.class);
  private final OrganizationServiceImpl service =
      new OrganizationServiceImpl(organizationConverter, organizationRepository);

  @AfterEach
  void clearAuditContext() {
    AuditContext.removeAuditContext();
  }

  @Test
  void updateReturnsAfterSavingExistingOrganization() {
    OrganizationEntity existing = organization("org-1", "Old", true);
    OrganizationEntity update = organization("org-1", "New", true);
    OrganizationUpdateParam param = updateParam("org-1", "New");
    when(organizationConverter.orgUpdateParamConvertToEntity(param)).thenReturn(update);
    when(organizationRepository.findById("org-1")).thenReturn(Optional.of(existing));

    service.updateOrg(param);

    verify(organizationRepository).save(existing);
    assertThat(existing.getName()).isEqualTo("New");
  }

  @Test
  void updateFailsWhenOrganizationDoesNotExist() {
    OrganizationUpdateParam param = updateParam("missing", "New");
    when(organizationConverter.orgUpdateParamConvertToEntity(param))
        .thenReturn(organization("missing", "New", true));
    when(organizationRepository.findById("missing")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.updateOrg(param))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.DEPARTMENT_NOT_EXIST.getCode()));
    verify(organizationRepository, never()).save(any(OrganizationEntity.class));
  }

  @Test
  void deleteReturnsAfterDeletingChildlessOrganization() {
    OrganizationEntity existing = organization("org-1", "Team", true);
    existing.setParentId("parent-1");
    when(organizationRepository.findById("org-1")).thenReturn(Optional.of(existing));
    when(organizationRepository.findByParentId(anyString())).thenReturn(List.of());
    when(organizationRepository.getOrgMemberList("org-1")).thenReturn(List.of());

    service.deleteOrg("org-1");

    verify(organizationRepository).deleteById("org-1");
    verify(organizationRepository).updateIsLeaf("parent-1", true);
  }

  @Test
  void deleteRejectsOrganizationWithChildren() {
    OrganizationEntity existing = organization("org-1", "Team", false);
    when(organizationRepository.findById("org-1")).thenReturn(Optional.of(existing));
    when(organizationRepository.findByParentId("org-1"))
        .thenReturn(List.of(organization("child", "Child", true)));

    assertThatThrownBy(() -> service.deleteOrg("org-1"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.DEPARTMENT_HAS_SUB_DEPARTMENT.getCode()));
    verify(organizationRepository, never()).deleteById(anyString());
  }

  @Test
  void deleteFailsWhenOrganizationDoesNotExist() {
    when(organizationRepository.findById("missing")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.deleteOrg("missing"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.DEPARTMENT_NOT_EXIST.getCode()));
  }

  private static OrganizationEntity organization(String id, String name, boolean leaf) {
    OrganizationEntity organization = new OrganizationEntity();
    organization.setId(id);
    organization.setName(name);
    organization.setLeaf(leaf);
    organization.setPath("/" + id);
    organization.setDisplayPath("/" + name);
    return organization;
  }

  private static OrganizationUpdateParam updateParam(String id, String name) {
    OrganizationUpdateParam param = new OrganizationUpdateParam();
    param.setId(id);
    param.setName(name);
    return param;
  }
}
