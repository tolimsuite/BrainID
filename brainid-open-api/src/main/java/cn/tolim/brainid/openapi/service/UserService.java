package cn.tolim.brainid.openapi.service;

import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.openapi.pojo.result.UserListResult;
import cn.tolim.brainid.openapi.pojo.result.UserResult;
import cn.tolim.brainid.openapi.pojo.save.UserCreateParam;
import cn.tolim.brainid.openapi.pojo.update.UserUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;

public interface UserService {

  Page<UserListResult> getUserList(PageModel page, UserListQuery query);

  void changeUserStatus(String id, UserStatus status);

  void createUser(UserCreateParam param);

  UserResult getUser(String id);

  void updateUser(UserUpdateParam param);

  void deleteUser(String id);

  String getUserIdByParams(String externalId, String phoneNumber, String email, String username);
}
