package cn.tolim.brainid.support.node;

import com.google.common.collect.Lists;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;

public class NodeUtils implements Serializable {
  @Serial private static final long serialVersionUID = -5246593302319669746L;

  public static <T extends BaseNode> List<T> getNodeList(List<T> list) {
    for (T li : list) {
      List<T> ts = Lists.newArrayList();

      for (T entity : list) {

        if (!li.getId().equals(entity.getId()) && li.getId().equals(entity.getParentId())) {

          ts.add(entity);
          li.setChildren(ts);

          entity.setLeaf(true);
        }
      }
    }
    list.removeIf(T::isLeaf);
    return list;
  }
}
