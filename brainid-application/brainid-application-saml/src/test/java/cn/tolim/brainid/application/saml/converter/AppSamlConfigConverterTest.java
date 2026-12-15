package cn.tolim.brainid.application.saml.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.saml.pojo.AppSamlSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppSamlConfigEntity;
import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class AppSamlConfigConverterTest {

  @Test
  void mapsSaveParamToEntity() {
    AppSamlSaveConfigParam param = new AppSamlSaveConfigParam();
    param.setSpEntityId("https://sp.example.com");
    param.setAcsUrl("https://sp.example.com/acs");
    param.setNameIdFormat(SamlNameIdFormat.EMAIL);
    param.setNameIdValueType(SamlNameIdValueType.EMAIL);
    param.setAssertionTimeToLive(600);
    param.setSignAssertion(true);

    AppSamlConfigEntity entity =
        new AppSamlConfigConverter().appSamlSaveConfigParamToEntity(param);

    assertThat(entity.getSpEntityId()).isEqualTo("https://sp.example.com");
    assertThat(entity.getAcsUrl()).isEqualTo("https://sp.example.com/acs");
    assertThat(entity.getNameIdFormat()).isEqualTo(SamlNameIdFormat.EMAIL);
    assertThat(entity.getNameIdValueType()).isEqualTo(SamlNameIdValueType.EMAIL);
    assertThat(entity.getAssertionTimeToLive()).isEqualTo(Duration.ofSeconds(600));
    assertThat(entity.getSignAssertion()).isTrue();
  }
}
