package cn.tolim.brainid.mgt.converter.app;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.mgt.pojo.result.app.AppGetResult;
import cn.tolim.brainid.mgt.pojo.update.app.AppUpdateParam;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AppConverterTest {

  private final AppConverter converter = new AppConverter();

  @Test
  void appGetResultIncludesOpenApiScopeAndOrganizationConfiguration() {
    AppEntity entity = new AppEntity();
    entity.setId("app-1");
    entity.setName("App");
    entity.setProtocol(AppProtocol.OIDC);
    entity.setIcon("https://example.com/icon.png");
    entity.setOpenApiScopes(Set.of("user:read"));
    entity.setOpenApiOrganizationIds(Set.of("org-1"));

    AppGetResult result = converter.entityConvertToAppResult(entity, List.of());

    assertThat(result.getOpenApiScopes()).containsExactly("user:read");
    assertThat(result.getOpenApiOrganizationIds()).containsExactly("org-1");
  }

  @Test
  void updateParamMapsOpenApiConfigurationToEntity() {
    AppUpdateParam param = new AppUpdateParam();
    param.setId("app-1");
    param.setOpenApiScopes(Set.of("user:read"));
    param.setOpenApiOrganizationIds(Set.of("org-1"));

    AppEntity entity = converter.appUpdateParamConverterToEntity(param);

    assertThat(entity.getOpenApiScopes()).containsExactly("user:read");
    assertThat(entity.getOpenApiOrganizationIds()).containsExactly("org-1");
  }
}
