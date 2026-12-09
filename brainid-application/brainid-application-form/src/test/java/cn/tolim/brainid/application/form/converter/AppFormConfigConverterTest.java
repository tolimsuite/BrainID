package cn.tolim.brainid.application.form.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.form.pojo.AppFormSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.communal.enums.app.FormEncryptType;
import cn.tolim.brainid.communal.enums.app.FormSubmitType;
import java.util.List;
import org.junit.jupiter.api.Test;

class AppFormConfigConverterTest {

  @Test
  void mapsSaveParamToEntity() {
    AppFormConfigEntity.OtherField otherField = new AppFormConfigEntity.OtherField();
    otherField.setFieldName("tenant");
    otherField.setFieldValue("brainid");

    AppFormSaveConfigParam param = new AppFormSaveConfigParam();
    param.setLoginUrl("https://login.example.com");
    param.setUsernameField("username");
    param.setPasswordField("password");
    param.setUsernameEncryptType(FormEncryptType.AES);
    param.setUsernameEncryptKey("username-key");
    param.setPasswordEncryptType(FormEncryptType.MD5);
    param.setPasswordEncryptKey("password-key");
    param.setSubmitType(FormSubmitType.POST);
    param.setOtherField(List.of(otherField));

    AppFormConfigEntity entity = new AppFormConfigConverter().appFormSaveConfigParamToEntity(param);

    assertThat(entity.getLoginUrl()).isEqualTo("https://login.example.com");
    assertThat(entity.getUsernameField()).isEqualTo("username");
    assertThat(entity.getPasswordField()).isEqualTo("password");
    assertThat(entity.getUsernameEncryptType()).isEqualTo(FormEncryptType.AES);
    assertThat(entity.getUsernameEncryptKey()).isEqualTo("username-key");
    assertThat(entity.getPasswordEncryptType()).isEqualTo(FormEncryptType.MD5);
    assertThat(entity.getPasswordEncryptKey()).isEqualTo("password-key");
    assertThat(entity.getSubmitType()).isEqualTo(FormSubmitType.POST);
    assertThat(entity.getOtherField()).containsExactly(otherField);
  }
}
