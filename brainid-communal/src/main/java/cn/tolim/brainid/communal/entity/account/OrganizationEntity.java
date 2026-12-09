package cn.tolim.brainid.communal.entity.account;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.account.OrganizationType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serial;
import java.util.Objects;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.Hibernate;
import org.hibernate.annotations.SoftDelete;

@Getter
@Setter
@ToString
@Entity
@Table(name = "brainid_organization")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class OrganizationEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = 8143944323232082295L;

  @Column(name = "name_")
  private String name;

  @Column(name = "code_")
  private String code;

  @Column(name = "type_")
  private OrganizationType type;

  @Column(name = "parent_id")
  private String parentId;

  @Column(name = "path_")
  private String path;

  @Column(name = "display_path")
  private String displayPath;

  @Column(name = "external_id")
  private String externalId;

  @Column(name = "data_origin")
  private String dataOrigin;

  @Column(name = "identity_source_id")
  private String identitySourceId;

  @Column(name = "order_")
  private Long order;

  @Column(name = "is_leaf")
  private Boolean leaf;

  @Column(name = "is_enabled")
  private Boolean enabled;

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
      return false;
    }
    OrganizationEntity entity = (OrganizationEntity) o;
    return getId() != null && Objects.equals(getId(), entity.getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
