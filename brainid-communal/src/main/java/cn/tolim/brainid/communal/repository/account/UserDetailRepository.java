package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface UserDetailRepository
    extends JpaRepository<UserDetailEntity, String>, UserDetailRepositoryCustomized {

  Optional<UserDetailEntity> findByUserId(String user);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByUserId(@Param("userId") String userId);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllByUserIdIn(Collection<String> userIds);

  List<UserDetailEntity> findAllByUserIdIn(List<String> userIds);
}
