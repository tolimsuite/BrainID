package cn.tolim.brainid.communal.entity.message;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.message.enums.MailProvider;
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
@Table(name = "brainid_mail_send_record")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class MailSendRecordEntity extends BaseEntity {

  @Column(name = "subject_")
  private String subject;

  @Column(name = "sender_")
  private String sender;

  @Column(name = "receiver_")
  private String receiver;

  @Column(name = "content_")
  private String content;

  @Column(name = "type_")
  private MailType type;

  @Column(name = "provider_")
  private MailProvider provider;

  @Column(name = "is_success")
  private Boolean success;

  @Column(name = "send_time")
  private LocalDateTime sendTime;
}
