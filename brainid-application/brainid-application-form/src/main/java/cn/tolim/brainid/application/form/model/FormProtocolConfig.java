package cn.tolim.brainid.application.form.model;

import cn.tolim.brainid.application.core.AbstractProtocolConfig;
import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.communal.enums.app.FormEncryptType;
import cn.tolim.brainid.communal.enums.app.FormSubmitType;
import java.io.Serial;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.SuperBuilder;
import org.springframework.util.CollectionUtils;

@EqualsAndHashCode(callSuper = true)
@Data
@SuperBuilder
public class FormProtocolConfig extends AbstractProtocolConfig {

  @Serial private static final long serialVersionUID = -3671812647788723766L;

  private String loginUrl;

  private String usernameField;

  private String passwordField;

  private FormEncryptType usernameEncryptType;

  private String usernameEncryptKey;

  private FormEncryptType passwordEncryptType;

  private String passwordEncryptKey;

  private FormSubmitType submitType;

  private List<AppFormConfigEntity.OtherField> otherField;

  private Boolean configured;

  public List<AppFormConfigEntity.OtherField> getOtherField() {
    return CollectionUtils.isEmpty(otherField) ? List.of() : otherField;
  }
}
