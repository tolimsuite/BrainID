package cn.tolim.brainid.communal.repository.app;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.AppGroupAssociationEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface AppGroupAssociationRepository
    extends JpaRepository<AppGroupAssociationEntity, String>,
        AppGroupAssociationRepositoryCustomized {

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  @Query(
      "DELETE FROM AppGroupAssociationEntity ass WHERE ass.groupId = :groupId and ass.app.id ="
          + " :appId ")
  void deleteByGroupIdAndAppId(@Param("groupId") String groupId, @Param("appId") String appId);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByApp(AppEntity appEntity);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllByGroupId(@Param(value = "groupId") String groupId);

  @Query("SELECT ass.groupId FROM AppGroupAssociationEntity ass WHERE ass.app.id = :appId")
  List<String> findGroupIdByAppId(String appId);

  List<AppGroupAssociationEntity> findByApp(AppEntity appEntity);
}
