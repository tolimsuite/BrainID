package cn.tolim.brainid.openapi.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.openapi.authorization.OpenApiAccessContext;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.converter.OrganizationConverter;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import cn.tolim.brainid.openapi.pojo.result.OrganizationChildResult;
import cn.tolim.brainid.openapi.pojo.save.OrganizationCreateParam;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class OrganizationServiceImplTest {

  private final OrganizationConverter organizationConverter = mock(OrganizationConverter.class);
  private final OrganizationRepository organizationRepository =
      mock(OrganizationRepository.class);
  private final OpenApiAccessContext accessContext = mock(OpenApiAccessContext.class);
  private final OrganizationServiceImpl service =
      new OrganizationServiceImpl(organizationConverter, organizationRepository, accessContext);

  @AfterEach
  void clearAuditContext() {
    AuditContext.removeAuditContext();
  }

  @Test
  void createRejectsMissingParentOrganization() {
    OrganizationCreateParam param = new OrganizationCreateParam();
    param.setParentId("missing-parent");
    param.setName("Child");
    OrganizationEntity entity = organization("child", "Child", true);
    when(organizationConverter.orgCreateParamConvertToEntity(param)).thenReturn(entity);
    when(organizationRepository.findById("missing-parent")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.createOrg(param))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.DEPARTMENT_NOT_EXIST.getCode()));
    verify(organizationRepository, never()).save(any(OrganizationEntity.class));
  }

  @Test
  void createRejectsParentOutsideAllowedOrganizationScope() {
    OrganizationCreateParam param = new OrganizationCreateParam();
    param.setParentId("parent-1");
    param.setName("Child");
    OrganizationEntity entity = organization("child", "Child", true);
    when(organizationConverter.orgCreateParamConvertToEntity(param)).thenReturn(entity);
    when(organizationRepository.findById("parent-1"))
        .thenReturn(Optional.of(organization("parent-1", "Parent", false)));
    doThrow(new OpenApiException(OpenApiStatus.ORGANIZATION_NOT_ALLOWED))
        .when(accessContext)
        .requireOrganizationAllowed("parent-1");

    assertThatThrownBy(() -> service.createOrg(param))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.ORGANIZATION_NOT_ALLOWED.getCode()));
    verify(organizationRepository, never()).save(any(OrganizationEntity.class));
  }

  @Test
  void getOrganizationRequiresOrganizationReadScope() {
    doThrow(new OpenApiException(OpenApiStatus.INSUFFICIENT_SCOPE))
        .when(accessContext)
        .requireScope(OpenApiScope.ORGANIZATION_READ);

    assertThatThrownBy(() -> service.getOrganizationById("org-1"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.INSUFFICIENT_SCOPE.getCode()));
    verify(organizationRepository, never()).findById("org-1");
  }

  @Test
  void getOrganizationRejectsOrganizationOutsideAllowedScope() {
    when(organizationRepository.findById("org-1"))
        .thenReturn(Optional.of(organization("org-1", "Team", true)));
    doThrow(new OpenApiException(OpenApiStatus.ORGANIZATION_NOT_ALLOWED))
        .when(accessContext)
        .requireOrganizationAllowed("org-1");

    assertThatThrownBy(() -> service.getOrganizationById("org-1"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.ORGANIZATION_NOT_ALLOWED.getCode()));
  }

  @Test
  void getChildOrganizationReturnsPagedChildrenWithTotal() {
    when(organizationRepository.findById("parent-1"))
        .thenReturn(Optional.of(organization("parent-1", "Parent", false)));
    org.springframework.data.domain.Page<OrganizationEntity> entityPage =
        new PageImpl<>(
            List.of(organization("child", "Child", true)),
            PageRequest.of(0, 2),
            5);
    when(organizationRepository.findByParentIdOrderByOrderAsc("parent-1", PageRequest.of(0, 2)))
        .thenReturn(entityPage);
    when(organizationConverter.entityConvertToChildOrgListResult(entityPage.getContent()))
        .thenReturn(List.of(new OrganizationChildResult()));
    PageModel pageModel = new PageModel();
    pageModel.setPageSize(2);

    Page<OrganizationChildResult> result = service.getChildOrganization("parent-1", pageModel);

    assertThat(result.getList()).hasSize(1);
    assertThat(result.getPagination().getTotal()).isEqualTo(5L);
    assertThat(result.getPagination().getTotalPages()).isEqualTo(3);
    assertThat(result.getPagination().getCurrent()).isEqualTo(1);
  }

  @Test
  void getChildOrganizationRejectsParentOutsideAllowedScope() {
    when(organizationRepository.findById("parent-1"))
        .thenReturn(Optional.of(organization("parent-1", "Parent", false)));
    doThrow(new OpenApiException(OpenApiStatus.ORGANIZATION_NOT_ALLOWED))
        .when(accessContext)
        .requireOrganizationAllowed("parent-1");

    assertThatThrownBy(() -> service.getChildOrganization("parent-1", new PageModel()))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.ORGANIZATION_NOT_ALLOWED.getCode()));
    verify(organizationRepository, never()).findByParentIdOrderByOrderAsc("parent-1", PageRequest.of(0, 10));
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
