package cn.tolim.brainid.communal.repository.account;

import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.po.OrganizationMemberPO;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface OrganizationMemberRepository
    extends JpaRepository<OrganizationMemberEntity, String>,
        OrganizationMemberCustomizedRepository {

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByOrgIdAndUserId(String orgId, String userId);

  List<OrganizationMemberEntity> findAllByOrgId(String orgId);

  List<OrganizationMemberEntity> findAllByUserId(String userId);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllByUserIdIn(Collection<String> userIds);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllByOrgIdIn(Collection<String> orgIds);

  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByUserId(@Param("id") String id);

  @Query(
      value =
          "SELECT NEW"
              + " cn.tolim.brainid.communal.entity.account.po.OrganizationMemberPO(om.id,om.userId,om.orgId,o.name,o.displayPath)"
              + " FROM OrganizationMemberEntity om LEFT JOIN OrganizationEntity o ON o.id= om.orgId"
              + " WHERE om.userId =:userId")
  List<OrganizationMemberPO> findAllPoByUserId(String userId);
}
