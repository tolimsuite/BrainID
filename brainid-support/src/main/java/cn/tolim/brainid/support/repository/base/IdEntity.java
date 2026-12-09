package cn.tolim.brainid.support.repository.base;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.io.Serial;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.UuidGenerator;

@Getter
@Setter
@ToString
@MappedSuperclass
public class IdEntity implements Serializable {

  @Serial private static final long serialVersionUID = -7087131058152893045L;

  @Id
  @UuidGenerator(style = UuidGenerator.Style.TIME)
  @Column(name = "id_")
  private String id;
}
