package cn.tolim.brainid.mgt.service.account;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.query.UserListNotInGroupQuery;
import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import cn.tolim.brainid.communal.enums.CheckValidityType;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.mgt.pojo.result.account.BatchUserResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserLoginAuditListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.ResetPasswordParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;

public interface UserService {

  Page<UserListResult> getUserList(PageModel page, UserListQuery query);

  Page<UserListResult> getUserListNotInGroup(PageModel page, UserListNotInGroupQuery query);

  Boolean resetUserPassword(ResetPasswordParam param);

  boolean changeUserStatus(String id, UserStatus status);

  Boolean createUser(UserCreateParam param);

  UserEntity getByExternalId(String id);

  UserResult getUser(String id);

  boolean updateUser(UserUpdateParam param);

  boolean deleteUser(String id);

  Boolean batchDeleteUser(String[] ids);

  Boolean userParamCheck(CheckValidityType type, String value, String id);

  Page<UserLoginAuditListResult> findUserLoginAuditList(String id, PageModel pageModel);

  List<BatchUserResult> batchGetUser(List<String> ids);
}
