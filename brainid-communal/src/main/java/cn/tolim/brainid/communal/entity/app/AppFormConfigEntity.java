package cn.tolim.brainid.communal.entity.app;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.app.FormEncryptType;
import cn.tolim.brainid.communal.enums.app.FormSubmitType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@ToString
@Entity
@Accessors(chain = true)
@Table(name = "brainid_app_form_config")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppFormConfigEntity extends BaseEntity {

  @Column(name = "app_id")
  private String appId;

  @Column(name = "login_url")
  private String loginUrl;

  @Column(name = "username_field")
  private String usernameField;

  @Column(name = "password_field")
  private String passwordField;

  @Column(name = "password_encrypt_type")
  private FormEncryptType passwordEncryptType;

  @Column(name = "password_encrypt_key")
  private String passwordEncryptKey;

  @Column(name = "username_encrypt_type")
  private FormEncryptType usernameEncryptType;

  @Column(name = "username_encrypt_key")
  private String usernameEncryptKey;

  @Column(name = "submit_type")
  private FormSubmitType submitType;

  @Column(name = "other_field")
  @JdbcTypeCode(SqlTypes.JSON)
  private List<OtherField> otherField;

  @Data
  @Schema(description = "Additional form information")
  public static class OtherField implements Serializable {

    private String fieldName;

    private String fieldValue;
  }
}
