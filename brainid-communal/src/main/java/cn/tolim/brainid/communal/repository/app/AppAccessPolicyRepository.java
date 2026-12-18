package cn.tolim.brainid.communal.repository.app;

import cn.tolim.brainid.communal.entity.app.AppAccessPolicyEntity;
import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface AppAccessPolicyRepository
    extends JpaRepository<AppAccessPolicyEntity, String>, AppAccessPolicyRepositoryCustomized {

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllByAppId(@Param("appId") String appId);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllBySubjectId(@Param("subjectId") String subjectId);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllBySubjectIdInAndSubjectType(
      @Param("subjectIds") Collection<String> subjectIds,
      @Param("subjectType") AppPolicySubjectType subjectType);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllBySubjectIdAndAppIdIn(
      @Param("subjectId") String subjectId, @Param("appIds") List<String> appIds);

  Optional<AppAccessPolicyEntity> findByAppIdAndSubjectIdAndSubjectType(
      String appId, String subjectId, AppPolicySubjectType subjectType);

  List<AppAccessPolicyEntity> findAllBySubjectIdAndSubjectType(
      String subjectId, AppPolicySubjectType subjectType);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @Query(value = "UPDATE AppAccessPolicyEntity SET enabled = :enabled WHERE id = :id")
  Integer updateStatus(@Param(value = "id") String id, @Param(value = "enabled") Boolean enabled);
}
