package cn.tolim.brainid.communal.entity.message;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.MessageCategory;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.support.repository.SoftDeleteConverter;
import cn.tolim.brainid.support.repository.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.hibernate.annotations.SoftDelete;

@Entity
@Accessors(chain = true)
@Getter
@Setter
@ToString
@Table(name = "brainid_sms_send_record")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class SmsSendRecordEntity extends BaseEntity {

  @Column(name = "phone_")
  private String phone;

  @Column(name = "content_")
  private String content;

  @Column(name = "type_")
  private SmsType type;

  @Column(name = "category_")
  private MessageCategory category;

  @Column(name = "provider_")
  private SmsProvider provider;

  @Column(name = "is_success")
  private Boolean success;

  @Column(name = "result_")
  private String result;

  @Column(name = "send_time")
  private LocalDateTime sendTime;
}
