package cn.tolim.brainid.communal.repository.account;

import static cn.tolim.brainid.communal.constant.AccountConstants.ORG_CACHE_NAME;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@CacheConfig(cacheNames = {ORG_CACHE_NAME})
public interface OrganizationRepository
    extends JpaRepository<OrganizationEntity, String>,
        JpaSpecificationExecutor<OrganizationEntity>,
        OrganizationRepositoryCustomized {

  Long countByName(String s);

  OrganizationEntity findByName(String name);

  @Cacheable(key = "'child:'+#p0", unless = "#result==null")
  List<OrganizationEntity> findByParentId(String parentId);

  @Cacheable(key = "'child_asc:'+#p0", unless = "#result==null || #result.isEmpty()")
  List<OrganizationEntity> findByParentIdOrderByOrderAsc(String parentId);

  Page<OrganizationEntity> findByParentIdOrderByOrderAsc(String parentId, Pageable pageable);

  @NonNull
  @Override
  @Cacheable(key = "#p0", unless = "#result==null")
  Optional<OrganizationEntity> findById(@NonNull String id);

  @Override
  @CacheEvict(allEntries = true)
  void deleteById(@NonNull String id);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE OrganizationEntity SET parentId =:parentId  WHERE id =:id")
  void moveOrganization(@Param(value = "id") String id, @Param(value = "parentId") String parentId);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE OrganizationEntity set leaf =:isLeaf WHERE id =:id")
  void updateIsLeaf(@Param(value = "id") String id, @Param(value = "isLeaf") Boolean isLeaf);

  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE OrganizationEntity set enabled =:status WHERE id =:id")
  Integer updateStatus(@Param(value = "id") String id, @Param(value = "status") Boolean status);

  @Query(value = "FROM OrganizationEntity WHERE name LIKE :keyWord OR code LIKE :keyWord")
  List<OrganizationEntity> findByNameLikeOrCodeLike(@Param(value = "keyWord") String keyWord);

  List<OrganizationEntity> findByIdInOrderByCreateTimeDesc(Collection<String> id);

  List<OrganizationEntity> findByIdentitySourceIdAndExternalIdIn(
      String identitySourceId, List<String> deptIdList);

  List<OrganizationEntity> findByIdentitySourceIdAndIdIn(
      String identitySourceId, List<String> orgIdList);

  Optional<OrganizationEntity> findByExternalId(String deptId);

  OrganizationEntity findByExternalIdAndIdentitySourceId(
      String externalId, String identitySourceId);

  Optional<OrganizationEntity> findByIdentitySourceIdAndExternalId(
      String identitySourceId, String externalId);

  List<OrganizationEntity> findByExternalIdInAndIdentitySourceId(
      List<String> externalId, String identitySourceId);

  List<OrganizationEntity> findByParentIdAndDataOriginAndIdentitySourceId(
      String parentId, String dataOrigin, String identitySourceId);

  List<OrganizationEntity> findByIdentitySourceId(String identitySourceId);

  List<OrganizationEntity> findByIdInOrderByOrderAsc(Collection<String> parentIds);

  @NonNull
  @Override
  @CacheEvict(allEntries = true)
  <S extends OrganizationEntity> S save(@NonNull S entity);

  @CacheEvict(allEntries = true)
  @Override
  void deleteAllById(@NonNull Iterable<? extends String> ids);

  @Query(
      value =
          """
              SELECT
                  usr.id
              FROM
                  UserEntity usr
                  INNER JOIN OrganizationMemberEntity om ON usr.id = om.userId
                  INNER JOIN OrganizationEntity organization ON organization.id = om.orgId
              WHERE
                  organization.id = :orgId OR LOCATE(:orgId, organization.path) > 0
          """)
  List<String> getOrgMemberList(@Param("orgId") String orgId);
}
