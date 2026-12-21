package cn.tolim.brainid.communal.repository.app;

import static cn.tolim.brainid.communal.constant.AccountConstants.ORG_CACHE_NAME;
import static cn.tolim.brainid.communal.constant.AppConstants.APP_CACHE_NAME;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@CacheConfig(cacheNames = {APP_CACHE_NAME})
public interface AppRepository
    extends JpaRepository<AppEntity, String>,
        JpaSpecificationExecutor<AppEntity>,
        AppRepositoryCustomized {

  @NonNull
  @Override
  @Caching(
      evict = {
        @CacheEvict(cacheNames = APP_CACHE_NAME, allEntries = true),
        @CacheEvict(cacheNames = ORG_CACHE_NAME, allEntries = true)
      })
  <S extends AppEntity> S save(@NonNull S entity);

  @Modifying
  @Caching(
      evict = {
        @CacheEvict(cacheNames = APP_CACHE_NAME, allEntries = true),
        @CacheEvict(cacheNames = ORG_CACHE_NAME, allEntries = true)
      })
  @Transactional(rollbackFor = Exception.class)
  @Query(value = "UPDATE AppEntity SET enabled = :enabled WHERE id = :id")
  Integer updateAppStatus(
      @Param(value = "id") String id, @Param(value = "enabled") Boolean enabled);

  @Override
  @Caching(
      evict = {
        @CacheEvict(cacheNames = APP_CACHE_NAME, allEntries = true),
        @CacheEvict(cacheNames = ORG_CACHE_NAME, allEntries = true)
      })
  void deleteById(@NonNull String id);

  @NonNull
  @Override
  @Cacheable(key = "#p0", unless = "#result==null")
  Optional<AppEntity> findById(@NonNull @Param(value = "id") String id);

  @Cacheable(key = "#p0", unless = "#result==null")
  Optional<AppEntity> findByClientId(String clientId);

  @NonNull
  @Cacheable(key = "#p0", unless = "#result==null")
  Optional<AppEntity> findByCode(String appCode);

  @NonNull List<AppEntity> findByIdIn(List<String> appIds);
}
