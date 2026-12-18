package cn.tolim.brainid.communal.repository.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_ACCOUNT_CACHE_NAME;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@CacheConfig(cacheNames = {APP_ACCOUNT_CACHE_NAME})
public interface AppAccountRepository
    extends JpaRepository<AppAccountEntity, String>, AppAccountRepositoryCustomized {

  @NonNull
  @Override
  @CacheEvict(allEntries = true)
  <S extends AppAccountEntity> S save(@NonNull S entity);

  @CacheEvict(allEntries = true)
  @Override
  void deleteById(@NonNull String id);

  @CacheEvict(allEntries = true)
  @Override
  void delete(@NonNull AppAccountEntity entity);

  @Cacheable(key = "#p0+':'+#p1", unless = "#result == null || #result.isEmpty()")
  List<AppAccountEntity> findByAppIdAndUserId(String appId, String userId);

  List<AppAccountEntity> findAllByUserId(String userId);

  Optional<AppAccountEntity> findByIdAndUserId(String id, String userId);

  Optional<AppAccountEntity> findByIdAndAppId(String id, String appId);

  @Cacheable(key = "'default:'+#p0+':'+#p1", unless = "#result==null")
  Optional<AppAccountEntity> findByAppIdAndUserIdAndDefaultedIsTrue(String appId, String userId);

  @Cacheable(key = "#p0+':'+#p1+':'+#p2", unless = "#result==null")
  Optional<AppAccountEntity> findByAppIdAndUserIdAndAccount(
      String appId, String userId, String account);

  @CacheEvict(allEntries = true)
  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteAllByAppId(@Param("appId") String appId);

  @CacheEvict(allEntries = true)
  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByUserId(@Param("userId") String userId);
}
