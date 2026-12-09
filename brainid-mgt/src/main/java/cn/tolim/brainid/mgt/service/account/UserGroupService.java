package cn.tolim.brainid.mgt.service.account;

import cn.tolim.brainid.communal.entity.account.UserGroupEntity;
import cn.tolim.brainid.communal.entity.account.query.UserGroupMemberListQuery;
import cn.tolim.brainid.mgt.pojo.query.account.UserGroupListQuery;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupMemberListResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserGroupCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserGroupUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;

public interface UserGroupService {

  Page<UserGroupListResult> getUserGroupList(PageModel page, UserGroupListQuery query);

  Boolean createUserGroup(UserGroupCreateParam param);

  Boolean updateUserGroup(UserGroupUpdateParam param);

  Boolean deleteUserGroup(String id);

  UserGroupEntity getUserGroup(String id);

  Page<UserGroupMemberListResult> getUserGroupMemberList(
      PageModel page, UserGroupMemberListQuery query);

  Boolean removeMember(String id, String userId);

  Boolean addMember(String groupId, String[] userIds);

  Boolean batchRemoveMember(String id, List<String> userIds);

  Long getUserGroupMemberCount(String groupId);
}
