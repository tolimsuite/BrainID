package cn.tolim.brainid.application.jwt.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.jwt.pojo.AppJwtSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppJwtConfigEntity;
import cn.tolim.brainid.communal.enums.app.JwtBindingType;
import cn.tolim.brainid.communal.enums.app.JwtIdTokenSubjectType;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class AppJwtConfigConverterTest {

  @Test
  void mapsSaveParamToEntity() {
    AppJwtSaveConfigParam param = new AppJwtSaveConfigParam();
    param.setRedirectUrl("https://app.example.com/callback");
    param.setTargetLinkUrl("https://app.example.com/home");
    param.setBindingType(JwtBindingType.POST);
    param.setIdTokenSubjectType(JwtIdTokenSubjectType.USER_ID);
    param.setIdTokenTimeToLive(600);
    param.setPostLogoutRedirectUri("https://app.example.com/logout");

    AppJwtConfigEntity entity = new AppJwtConfigConverter().appJwtSaveConfigParamToEntity(param);

    assertThat(entity.getRedirectUrl()).isEqualTo("https://app.example.com/callback");
    assertThat(entity.getTargetLinkUrl()).isEqualTo("https://app.example.com/home");
    assertThat(entity.getBindingType()).isEqualTo(JwtBindingType.POST);
    assertThat(entity.getIdTokenSubjectType()).isEqualTo(JwtIdTokenSubjectType.USER_ID);
    assertThat(entity.getIdTokenTimeToLive()).isEqualTo(Duration.ofSeconds(600));
    assertThat(entity.getPostLogoutRedirectUri()).isEqualTo("https://app.example.com/logout");
  }
}
