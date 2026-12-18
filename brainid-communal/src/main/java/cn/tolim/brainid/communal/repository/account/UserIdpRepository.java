package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.ThirdPartyUserEntity;
import cn.tolim.brainid.communal.entity.account.UserIdpBindEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface UserIdpRepository
    extends JpaRepository<UserIdpBindEntity, String>, UserIdpRepositoryCustomized {

  long countByThirdPartyUser(ThirdPartyUserEntity thirdPartyUserEntity);

  Optional<UserIdpBindEntity> findByIdAndUserId(String id, String userId);

  List<UserIdpBindEntity> findAllByUserId(String userId);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllByUserIdIn(Collection<String> userIds);
}
