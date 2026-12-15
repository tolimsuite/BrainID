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
@Table(name = "brainid_app_cas_config")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class AppCasConfigEntity extends BaseEntity {

  @Column(name = "app_id")
  private String appId;

  @Column(name = "service_urls")
  @JdbcTypeCode(SqlTypes.JSON)
  private Set<String> serviceUrls;

  @Column(name = "ticket_time_to_live")
  private Duration ticketTimeToLive;

  @Column(name = "pgt_time_to_live")
  private Duration pgtTimeToLive;
}
