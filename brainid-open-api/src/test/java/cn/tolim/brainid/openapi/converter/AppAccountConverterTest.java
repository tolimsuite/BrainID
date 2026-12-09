package cn.tolim.brainid.openapi.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.entity.app.po.AppAccountPO;
import cn.tolim.brainid.openapi.pojo.result.AppAccountListResult;
import cn.tolim.brainid.openapi.pojo.save.AppAccountCreateParam;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class AppAccountConverterTest {

  private final AppAccountConverter converter = new AppAccountConverter();

  @Test
  void mapsAppAccountEntityToResult() {
    AppAccountPO po =
        new AppAccountPO(
            "account-id",
            "app-id",
            "user-id",
            "account-name",
            LocalDateTime.of(2026, 1, 1, 0, 0),
            true,
            "alice",
            "App",
            null,
            "form",
            null);

    AppAccountListResult result = converter.entityConvertToAppAccountResult(po);

    assertThat(result.getId()).isEqualTo("account-id");
    assertThat(result.getAppId()).isEqualTo("app-id");
    assertThat(result.getUserId()).isEqualTo("user-id");
    assertThat(result.getUsername()).isEqualTo("alice");
    assertThat(result.getAccount()).isEqualTo("account-name");
    assertThat(result.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 1, 1, 0, 0));
  }

  @Test
  void mapsCreateParamToEntity() {
    AppAccountCreateParam param = new AppAccountCreateParam();
    param.setAppId("app-id");
    param.setUserId("user-id");
    param.setAccount("account-name");
    param.setDefaulted(true);

    AppAccountEntity entity = converter.appAccountCreateParamConvertToEntity(param);

    assertThat(entity.getAppId()).isEqualTo("app-id");
    assertThat(entity.getUserId()).isEqualTo("user-id");
    assertThat(entity.getAccount()).isEqualTo("account-name");
    assertThat(entity.getDefaulted()).isTrue();
  }
}
