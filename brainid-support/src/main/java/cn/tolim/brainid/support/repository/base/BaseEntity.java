package cn.tolim.brainid.support.repository.base;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import java.io.Serial;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@Setter
@ToString
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity extends IdEntity {

  public static final String CREATE_BY = "createBy";
  public static final String CREATE_TIME = "createTime";
  public static final String LAST_MODIFIED_BY = "updateBy";
  public static final String LAST_MODIFIED_TIME = "updateTime";
  public static final String IS_DELETED_COLUMN = "is_deleted";

  @Serial private static final long serialVersionUID = 2455905713747945465L;

  @CreatedBy
  @Column(name = "create_by")
  private String createBy;

  @CreatedDate
  @JsonFormat
  @Column(name = "create_time")
  private LocalDateTime createTime;

  @LastModifiedBy
  @Column(name = "update_by")
  private String updateBy;

  @LastModifiedDate
  @JsonFormat
  @Column(name = "update_time")
  private LocalDateTime updateTime;

  @Column(name = "remark_")
  private String remark;
}
