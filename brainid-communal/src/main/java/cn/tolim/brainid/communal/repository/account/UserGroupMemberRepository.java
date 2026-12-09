package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.UserGroupMemberEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface UserGroupMemberRepository
    extends JpaRepository<UserGroupMemberEntity, String>, UserGroupMemberRepositoryCustomized {

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByGroupIdAndUserId(@Param("groupId") String groupId, @Param("userId") String userId);

  List<UserGroupMemberEntity> findByUserId(@Param("userId") String userId);

  List<UserGroupMemberEntity> findByGroupId(String groupId);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllByUserIdIn(Collection<String> userIds);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByUserId(@Param("id") String id);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByGroupId(@Param("groupId") String groupId);
}
