package cn.tolim.brainid.mgt.converter.account;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.enums.account.OrganizationType;
import cn.tolim.brainid.mgt.pojo.result.account.OrganizationChildResult;
import cn.tolim.brainid.mgt.pojo.save.account.OrganizationCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.OrganizationUpdateParam;
import org.junit.jupiter.api.Test;

class OrganizationConverterTest {

  private final OrganizationConverter converter = new OrganizationConverter();

  @Test
  void createsEntityWithDefaults() {
    OrganizationCreateParam param = new OrganizationCreateParam();
    param.setName("Engineering");
    param.setCode("engineering");
    param.setType(OrganizationType.DEPARTMENT);

    OrganizationEntity entity = converter.orgCreateParamConvertToEntity(param);

    assertThat(entity.getName()).isEqualTo("Engineering");
    assertThat(entity.getCode()).isEqualTo("engineering");
    assertThat(entity.getParentId()).isEqualTo("root");
    assertThat(entity.getOrder()).isEqualTo(9999L);
    assertThat(entity.getLeaf()).isTrue();
    assertThat(entity.getEnabled()).isTrue();
    assertThat(entity.getExternalId()).isNotBlank();
  }

  @Test
  void updatesEditableEntityFields() {
    OrganizationUpdateParam param = new OrganizationUpdateParam();
    param.setId("org-1");
    param.setName("Platform");
    param.setType(OrganizationType.COMPANY);
    param.setOrder("10");
    param.setEnabled(false);

    OrganizationEntity entity = converter.orgUpdateParamConvertToEntity(param);

    assertThat(entity.getId()).isEqualTo("org-1");
    assertThat(entity.getName()).isEqualTo("Platform");
    assertThat(entity.getOrder()).isEqualTo(10L);
    assertThat(entity.getEnabled()).isFalse();
  }

  @Test
  void mapsChildResult() {
    OrganizationEntity entity = new OrganizationEntity();
    entity.setId("org-1");
    entity.setName("Platform");
    entity.setCode("platform");
    entity.setType(OrganizationType.DEPARTMENT);
    entity.setOrder(5L);

    OrganizationChildResult result = converter.entityConvertToChildOrgListResult(entity);

    assertThat(result.getId()).isEqualTo("org-1");
    assertThat(result.getType()).isEqualTo(OrganizationType.DEPARTMENT.getDesc());
    assertThat(result.getOrder()).isEqualTo(5);
  }
}
