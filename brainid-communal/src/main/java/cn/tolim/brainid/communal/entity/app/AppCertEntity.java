package cn.tolim.brainid.communal.entity.app;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigInteger;
import java.time.LocalDateTime;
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
@Table(name = "brainid_app_cert")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppCertEntity extends BaseEntity {

  public static final String APP_ID_FIELD_NAME = "appId";

  public static final String USING_TYPE_FIELD_NAME = "usingType";

  @Column(name = "app_id")
  private String appId;

  @Column(name = "serial_")
  private BigInteger serial;

  @Column(name = "subject_")
  private String subject;

  @Column(name = "issuer_")
  private String issuer;

  @Column(name = "begin_date")
  private LocalDateTime beginDate;

  @Column(name = "end_date")
  private LocalDateTime endDate;

  @Column(name = "validity_")
  private Integer validity;

  @Column(name = "sign_algo")
  private String signAlgo;

  @Column(name = "key_long")
  private Integer keyLong;

  @Column(name = "private_key")
  private String privateKey;

  @Column(name = "public_key")
  private String publicKey;

  @Column(name = "cert_")
  private String cert;

  @Column(name = "using_type")
  private AppCertUsingType usingType;
}
