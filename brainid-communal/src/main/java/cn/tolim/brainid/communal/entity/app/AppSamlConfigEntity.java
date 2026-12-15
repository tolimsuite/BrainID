package cn.tolim.brainid.communal.entity.app;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.app.SamlNameIdFormat;
import cn.tolim.brainid.communal.enums.app.SamlNameIdValueType;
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
@Table(name = "brainid_app_saml_config")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppSamlConfigEntity extends BaseEntity {

  @Column(name = "app_id")
  private String appId;

  @Column(name = "sp_entity_id")
  private String spEntityId;

  @Column(name = "acs_url")
  private String acsUrl;

  @Column(name = "name_id_format")
  private SamlNameIdFormat nameIdFormat;

  @Column(name = "name_id_value_type")
  private SamlNameIdValueType nameIdValueType;

  @Column(name = "assertion_time_to_live")
  private Duration assertionTimeToLive;

  @Column(name = "sign_assertion")
  private Boolean signAssertion;

  @Column(name = "slo_url")
  private String sloUrl;

  @Column(name = "sp_signing_certificate")
  private String spSigningCertificate;

  @Column(name = "require_signed_requests")
  private Boolean requireSignedRequests;

  @Column(name = "encrypt_assertion")
  private Boolean encryptAssertion;

  @Column(name = "sp_encryption_certificate")
  private String spEncryptionCertificate;
}
