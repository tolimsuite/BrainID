package cn.tolim.brainid.support.node;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
public class BaseNode implements Serializable {
  @Serial private static final long serialVersionUID = -5466485813134628177L;

  private String id;

  private String parentId;

  private boolean leaf;

  private List<? extends BaseNode> children;
}
