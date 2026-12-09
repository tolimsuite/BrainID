package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import java.util.Optional;

public interface UserIdpRepositoryCustomized {

  Optional<UserIdpBindPO> selectById(String id);

  Optional<UserIdpBindPO> findByIdpIdAndOpenId(String idpId, String openId);

  Optional<UserIdpBindPO> findByIdpIdAndUserId(String idpId, String userId);

  Iterable<UserIdpBindPO> getUserIdpBindList(String userId);
}
