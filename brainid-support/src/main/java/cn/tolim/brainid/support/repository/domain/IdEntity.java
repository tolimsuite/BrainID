package cn.tolim.brainid.support.repository.domain;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.io.Serial;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.GenericGenerator;

@Getter
@Setter
@ToString
@MappedSuperclass
public class IdEntity<PK extends Serializable> implements Serializable {
  @Serial private static final long serialVersionUID = -7087131058152893045L;

  @Id
  @GeneratedValue(generator = "snowflake")
  @GenericGenerator(
      name = "snowflake",
      strategy = "cn.tolim.brainid.support.repository.id.SnowflakeIdGenerator")
  @Column(name = "id_")
  private PK id;
}
