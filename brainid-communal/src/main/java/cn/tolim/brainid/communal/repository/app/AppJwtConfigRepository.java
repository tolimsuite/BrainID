package cn.tolim.brainid.communal.repository.app;

import static cn.tolim.brainid.communal.constant.AppConstants.JWT_CONFIG_CACHE_NAME;

import cn.tolim.brainid.communal.entity.app.AppJwtConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppJwtConfigPO;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@CacheConfig(cacheNames = {JWT_CONFIG_CACHE_NAME})
public interface AppJwtConfigRepository extends JpaRepository<AppJwtConfigEntity, String> {

  @CacheEvict(allEntries = true)
  @Modifying
  @Transactional(rollbackFor = Exception.class)
  void deleteByAppId(@Param("appId") String appId);

  @CacheEvict(allEntries = true)
  @Override
  void deleteById(@NonNull String id);

  @NonNull
  @Override
  @CacheEvict(allEntries = true)
  <S extends AppJwtConfigEntity> S save(@NonNull S entity);

  Optional<AppJwtConfigEntity> findByAppId(String appId);

  @Query(
      value =
          "SELECT NEW"
              + " cn.tolim.brainid.communal.entity.app.po.AppJwtConfigPO(jc,a.code,a.name,a.template,a.clientId,a.clientSecret,a.initLoginUrl,a.authorizationType,a.enabled,a.configured)"
              + " FROM AppEntity a INNER JOIN AppJwtConfigEntity jc ON a.id = jc.appId WHERE a.id"
              + " =:appId")
  AppJwtConfigPO getByAppId(String appId);

  @Query(
      value =
          "SELECT NEW"
              + " cn.tolim.brainid.communal.entity.app.po.AppJwtConfigPO(jc,a.code,a.name,a.template,a.clientId,a.clientSecret,a.initLoginUrl,a.authorizationType,a.enabled,a.configured)"
              + " FROM AppEntity a INNER JOIN AppJwtConfigEntity jc ON a.id = jc.appId WHERE a.code"
              + " =:appCode")
  AppJwtConfigPO findByAppCode(String appCode);
}
