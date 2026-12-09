package cn.tolim.brainid.support.repository.domain;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.io.Serial;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
@MappedSuperclass
public abstract class BaseTenantEntity<PK extends Serializable> extends BaseEntity<PK> {
  public static final String TENANT = "tenant";
  public static final String TENANT_COLUMN = "tenant_";
  public static final String ANONYMOUS_TENANT = "anonymousTenant";
  @Serial private static final long serialVersionUID = 4720107236271252583L;

  @Column(name = TENANT_COLUMN)
  private String tenant;
}
