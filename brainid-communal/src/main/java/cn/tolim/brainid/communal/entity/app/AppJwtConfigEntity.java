package cn.tolim.brainid.communal.entity.app;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.app.JwtBindingType;
import cn.tolim.brainid.communal.enums.app.JwtIdTokenSubjectType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.SoftDelete;

@Getter
@Setter
@ToString
@Entity
@Accessors(chain = true)
@Table(name = "brainid_app_jwt_config")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppJwtConfigEntity extends BaseEntity {

  @Column(name = "app_id")
  private String appId;

  @Column(name = "redirect_url")
  private String redirectUrl;

  @Column(name = "target_link_url")
  private String targetLinkUrl;

  @Column(name = "binding_type")
  private JwtBindingType bindingType;

  @Column(name = "id_token_subject_type")
  private JwtIdTokenSubjectType idTokenSubjectType;

  @Column(name = "id_token_time_to_live")
  private Duration idTokenTimeToLive;

  @Column(name = "post_logout_redirect_uri")
  private String postLogoutRedirectUri;
}
