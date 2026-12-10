package cn.tolim.brainid.communal.entity.authn;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serial;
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
@Table(name = "brainid_identity_provider")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class IdentityProviderEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = -7936931011805155568L;

  public static final String CATEGORY_FIELD_NAME = "category";

  public static final String NAME_FIELD_NAME = "name";

  @Column(name = "name_")
  private String name;

  @Column(name = "code_")
  private String code;

  @Column(name = "type_")
  private String type;

  @Column(name = "category_")
  private String category;

  @Column(name = "config_")
  @JdbcTypeCode(SqlTypes.JSON)
  private String config;

  @Column(name = "is_enabled")
  private Boolean enabled;

  @Column(name = "is_displayed")
  private Boolean displayed;
}
