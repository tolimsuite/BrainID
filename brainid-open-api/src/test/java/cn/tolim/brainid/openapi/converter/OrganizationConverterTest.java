package cn.tolim.brainid.openapi.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.enums.account.OrganizationType;
import cn.tolim.brainid.openapi.pojo.save.OrganizationCreateParam;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import cn.tolim.brainid.support.security.userdetails.DataOrigin;
import org.junit.jupiter.api.Test;

class OrganizationConverterTest {

  private final OrganizationConverter converter = new OrganizationConverter();

  @Test
  void mapsCreateParamWithDefaults() {
    OrganizationCreateParam param = new OrganizationCreateParam();
    param.setName("Engineering");
    param.setCode("engineering");
    param.setType(OrganizationType.DEPARTMENT);

    OrganizationEntity entity = converter.orgCreateParamConvertToEntity(param);

    assertThat(entity.getName()).isEqualTo("Engineering");
    assertThat(entity.getCode()).isEqualTo("engineering");
    assertThat(entity.getType()).isEqualTo(OrganizationType.DEPARTMENT);
    assertThat(entity.getParentId()).isEqualTo("root");
    assertThat(entity.getExternalId()).isNotBlank();
    assertThat(entity.getDataOrigin()).isEqualTo(DataOrigin.INPUT.getType());
    assertThat(entity.getLeaf()).isTrue();
    assertThat(entity.getEnabled()).isTrue();
    assertThat(entity.getOrder()).isEqualTo(9999L);
  }

  @Test
  void mapsCreateEnabledFlag() {
    OrganizationCreateParam param = new OrganizationCreateParam();
    param.setName("Disabled");
    param.setType(OrganizationType.DEPARTMENT);
    param.setEnabled(false);

    OrganizationEntity entity = converter.orgCreateParamConvertToEntity(param);

    assertThat(entity.getEnabled()).isFalse();
  }

  @Test
  void mapsUpdateParam() {
    OrganizationUpdateParam param = new OrganizationUpdateParam();
    param.setId("organization-id");
    param.setName("Platform");
    param.setType(OrganizationType.GROUP);
    param.setOrder("10");
    param.setEnabled(false);

    OrganizationEntity entity = converter.orgUpdateParamConvertToEntity(param);

    assertThat(entity.getId()).isEqualTo("organization-id");
    assertThat(entity.getName()).isEqualTo("Platform");
    assertThat(entity.getType()).isEqualTo(OrganizationType.GROUP);
    assertThat(entity.getOrder()).isEqualTo(10L);
    assertThat(entity.getEnabled()).isFalse();
  }
}
