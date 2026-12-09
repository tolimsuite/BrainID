package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.entity.account.query.UserListNotInGroupQuery;
import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserRepositoryCustomized {

  Page<UserPO> getUserList(UserListQuery query, Pageable pageable);

  Page<UserPO> getUserListNotInGroupId(UserListNotInGroupQuery query, Pageable pageable);

  List<UserEntity> findAllByOrgIdNotExistAndIdentitySourceId(String identitySourceId);

  void batchSave(List<UserEntity> list);

  void batchUpdate(List<UserEntity> list);
}
