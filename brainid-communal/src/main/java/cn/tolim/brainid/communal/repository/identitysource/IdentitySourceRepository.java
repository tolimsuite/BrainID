package cn.tolim.brainid.communal.repository.identitysource;

import cn.tolim.brainid.communal.constant.AccountConstants;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@CacheConfig(cacheNames = {AccountConstants.IDS_CACHE_NAME})
public interface IdentitySourceRepository
    extends JpaRepository<IdentitySourceEntity, String>,
        JpaSpecificationExecutor<IdentitySourceEntity> {

  @NonNull
  @Override
  @Cacheable(key = "#p0", unless = "#result==null")
  Optional<IdentitySourceEntity> findById(@NonNull @Param(value = "id") String id);

  @Cacheable
  List<IdentitySourceEntity> findByEnabledIsTrue();

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE IdentitySourceEntity SET enabled=:enabled where id=:id")
  Integer updateIdentitySourceStatus(
      @Param(value = "id") String id, @Param(value = "enabled") Boolean enabled);

  @Override
  @NonNull
  @CacheEvict(allEntries = true)
  <S extends IdentitySourceEntity> S save(@NonNull S entity);

  @Override
  @CacheEvict(allEntries = true)
  void deleteById(@NonNull String id);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE IdentitySourceEntity SET strategyConfig = :strategyConfig where id = :id")
  void updateStrategyConfig(
      @Param(value = "id") String id, @Param(value = "strategyConfig") String strategyConfig);

  Optional<IdentitySourceEntity> findByCode(String code);
}
