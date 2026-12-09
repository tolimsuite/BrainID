package cn.tolim.brainid.communal.entity.setting;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import cn.tolim.brainid.communal.enums.MailType;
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
import org.hibernate.annotations.SoftDelete;

@Getter
@Setter
@ToString
@Entity
@Accessors(chain = true)
@Table(name = "brainid_mail_template")
@SoftDelete(columnName = IS_DELETED_COLUMN, converter = SoftDeleteConverter.class)
public class MailTemplateEntity extends BaseEntity {

  @Serial private static final long serialVersionUID = 5983857137670090984L;

  @Column(name = "type_")
  private MailType type;

  @Column(name = "sender_")
  private String sender;

  @Column(name = "subject_")
  private String subject;

  @Column(name = "content_")
  private String content;
}
