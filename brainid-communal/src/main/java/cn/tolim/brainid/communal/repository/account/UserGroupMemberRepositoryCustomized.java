package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.entity.account.query.UserGroupMemberListQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserGroupMemberRepositoryCustomized {

  Page<UserPO> getUserGroupMemberList(UserGroupMemberListQuery query, Pageable pageable);
}
