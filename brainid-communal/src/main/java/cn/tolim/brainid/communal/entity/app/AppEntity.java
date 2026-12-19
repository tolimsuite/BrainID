package cn.tolim.brainid.communal.entity.app;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;
import static jakarta.persistence.FetchType.LAZY;

import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.*;
import java.util.List;
import java.util.Set;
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
@Table(name = "brainid_app")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppEntity extends BaseEntity {

  @Column(name = "name_")
  private String name;

  @Column(name = "code_")
  private String code;

  @Column(name = "client_id")
  private String clientId;

  @Column(name = "client_secret")
  private String clientSecret;

  @Column(name = "template_")
  private String template;

  @Column(name = "protocol_")
  private AppProtocol protocol;

  @Column(name = "type_")
  private AppType type;

  @Column(name = "icon_")
  private String icon;

  @Column(name = "init_login_url")
  private String initLoginUrl;

  @Column(name = "authorization_type")
  private AuthorizationType authorizationType;

  @Column(name = "is_enabled")
  private Boolean enabled;

  @Column(name = "is_configured")
  private Boolean configured;

  @Column(name = "open_api_scopes")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> openApiScopes;

  @Column(name = "open_api_organization_ids")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> openApiOrganizationIds;

  @ToString.Exclude
  @OneToMany(mappedBy = "app", fetch = LAZY)
  private List<AppGroupAssociationEntity> groups;
}
