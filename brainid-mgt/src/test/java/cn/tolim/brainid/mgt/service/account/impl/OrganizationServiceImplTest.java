package cn.tolim.brainid.mgt.service.account.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.mgt.converter.account.OrganizationConverter;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OrganizationServiceImplTest {

  private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
  private final OrganizationServiceImpl service =
      new OrganizationServiceImpl(
          mock(OrganizationConverter.class),
          organizationRepository,
          mock(AppAccessPolicyRepository.class));

  @Test
  void moveRejectsMovingAnOrganizationUnderItsOwnDescendant() {
    OrganizationEntity node = organization("node", "root");
    OrganizationEntity child = organization("child", "node");
    OrganizationEntity grandchild = organization("grandchild", "child");
    when(organizationRepository.findById("node")).thenReturn(Optional.of(node));
    when(organizationRepository.findById("grandchild")).thenReturn(Optional.of(grandchild));
    when(organizationRepository.findById("child")).thenReturn(Optional.of(child));

    assertThatThrownBy(() -> service.moveOrganization("node", "grandchild"))
        .isInstanceOf(BrainIdException.class)
        .hasMessage(Messages.get("error.mgt.organization.move_under_itself"));
    verify(organizationRepository, never()).save(any());
  }

  @Test
  void moveRejectsMovingIntoTheNodeItself() {
    OrganizationEntity node = organization("node", "root");
    when(organizationRepository.findById("node")).thenReturn(Optional.of(node));

    assertThatThrownBy(() -> service.moveOrganization("node", "node"))
        .isInstanceOf(BrainIdException.class)
        .hasMessage(Messages.get("error.mgt.organization.move_under_itself"));
    verify(organizationRepository, never()).save(any());
  }

  private OrganizationEntity organization(String id, String parentId) {
    OrganizationEntity organization = new OrganizationEntity();
    organization.setId(id);
    organization.setParentId(parentId);
    organization.setName(id);
    return organization;
  }
}
