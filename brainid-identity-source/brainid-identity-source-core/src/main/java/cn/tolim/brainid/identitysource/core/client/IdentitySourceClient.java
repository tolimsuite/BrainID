package cn.tolim.brainid.identitysource.core.client;

import cn.tolim.brainid.identitysource.core.domain.Dept;
import cn.tolim.brainid.identitysource.core.domain.User;
import java.util.ArrayList;
import java.util.List;

public interface IdentitySourceClient {

  default List<User> getUserList(Dept dept) {
    List<User> list = new ArrayList<>(getUserList(dept.getDeptId()));
    List<Dept> children = dept.getChildren();
    if (!dept.isLeaf()) {
      children.forEach(item -> list.addAll(getUserList(item)));
    }
    return list;
  }

  Dept getDept(String id);

  List<Dept> getDeptList(String id);

  List<Dept> getDeptList();

  User getUser(String id);

  List<User> getUserList(String deptId);

  List<User> getUserList();
}
