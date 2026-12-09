package cn.tolim.brainid.identitysource.core.domain;

import java.io.Serializable;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.util.CollectionUtils;

@Data
@NoArgsConstructor
public class Dept implements Serializable {

  private String deptId;

  private String parentId;

  private String name;

  private Long order;

  private List<Dept> children;

  public boolean isLeaf() {
    return CollectionUtils.isEmpty(children);
  }
}
