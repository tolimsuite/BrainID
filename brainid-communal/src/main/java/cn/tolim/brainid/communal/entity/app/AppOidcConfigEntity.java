package cn.tolim.brainid.communal.entity.app;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Duration;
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
@Table(name = "brainid_app_oidc_config")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppOidcConfigEntity extends BaseEntity {

  @Column(name = "app_id")
  private String appId;

  @Column(name = "client_auth_methods")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> clientAuthMethods;

  @Column(name = "auth_grant_types")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> authGrantTypes;

  @Column(name = "response_types")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> responseTypes;

  @Column(name = "redirect_uris")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> redirectUris;

  @Column(name = "post_logout_redirect_uris")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> postLogoutRedirectUris;

  @Column(name = "grant_scopes")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> grantScopes;

  @Column(name = "require_auth_consent")
  private Boolean requireAuthConsent;

  @Column(name = "require_proof_key")
  private Boolean requireProofKey;

  @Column(name = "token_endpoint_auth_signing_algorithm")
  private String tokenEndpointAuthSigningAlgorithm;

  @Column(name = "refresh_token_time_to_live")
  private Duration refreshTokenTimeToLive;

  @Column(name = "authorization_code_time_to_live")
  private Duration authorizationCodeTimeToLive;

  @Column(name = "device_code_time_to_live")
  private Duration deviceCodeTimeToLive;

  @Column(name = "id_token_time_to_live")
  private Duration idTokenTimeToLive;

  @Column(name = "access_token_time_to_live")
  private Duration accessTokenTimeToLive;

  @Column(name = "id_token_signature_algorithm")
  private String idTokenSignatureAlgorithm;

  @Column(name = "access_token_format")
  private String accessTokenFormat;

  @Column(name = "reuse_refresh_token")
  private Boolean reuseRefreshToken;
}
