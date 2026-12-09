package cn.tolim.brainid.communal.repository.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_CERT_CACHE_NAME;

import cn.tolim.brainid.communal.entity.app.AppCertEntity;
import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

@CacheConfig(cacheNames = {APP_CERT_CACHE_NAME})
public interface AppCertRepository extends JpaRepository<AppCertEntity, String> {

  @Cacheable(key = "#p1.code+':'+#p0", unless = "#result==null")
  Optional<AppCertEntity> findByAppIdAndUsingType(String appId, AppCertUsingType usingType);

  @NonNull
  @Override
  @CacheEvict(allEntries = true)
  <S extends AppCertEntity> S save(@NonNull S entity);

  @CacheEvict(allEntries = true)
  @Override
  void deleteById(@NonNull String id);

  @CacheEvict(allEntries = true)
  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByAppId(@Param("appId") String appId);

  @NonNull
  @Override
  @Cacheable
  Optional<AppCertEntity> findById(@NonNull String id);
}
