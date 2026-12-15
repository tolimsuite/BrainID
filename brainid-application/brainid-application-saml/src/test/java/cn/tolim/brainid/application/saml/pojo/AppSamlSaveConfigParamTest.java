package cn.tolim.brainid.application.saml.pojo;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AppSamlSaveConfigParamTest {

  @Test
  void deserializesEnumCodesFromConfigurationMap() {
    String json =
        "{\"spEntityId\":\"https://sp.example.com\","
            + "\"acsUrl\":\"https://sp.example.com/acs\","
            + "\"nameIdFormat\":\"email\","
            + "\"nameIdValueType\":\"user_id\","
            + "\"assertionTimeToLive\":300,"
            + "\"signAssertion\":true}";
    AppSamlSaveConfigParam param =
        JsonMapper.builder().build().readValue(json, AppSamlSaveConfigParam.class);

    assertThat(param.getNameIdFormat()).isEqualTo(SamlNameIdFormat.EMAIL);
    assertThat(param.getNameIdValueType()).isEqualTo(SamlNameIdValueType.USER_ID);
  }
}
