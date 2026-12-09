package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import java.util.ArrayList;
import java.util.List;

public interface UserDetailRepositoryCustomized {

  void batchSave(List<UserDetailEntity> list);

  void batchUpdate(ArrayList<UserDetailEntity> list);
}
