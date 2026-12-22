package cn.tolim.brainid.communal.repository.authn;

import cn.tolim.brainid.communal.entity.authn.UserMfaCredentialEntity;
import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface UserMfaCredentialRepository
    extends JpaRepository<UserMfaCredentialEntity, String> {

  Optional<UserMfaCredentialEntity> findByUserIdAndMethod(String userId, MfaMethod method);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @Query(
      "UPDATE UserMfaCredentialEntity c SET c.lastUsedStep = :step"
          + " WHERE c.id = :id AND (c.lastUsedStep IS NULL OR c.lastUsedStep < :step)")
  int markStepUsed(@Param("id") String id, @Param("step") Long step);
}
