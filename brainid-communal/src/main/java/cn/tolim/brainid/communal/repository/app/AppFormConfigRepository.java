package cn.tolim.brainid.communal.repository.app;

import static cn.tolim.brainid.communal.constant.AppConstants.FORM_CONFIG_CACHE_NAME;

import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppFormConfigPO;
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
@CacheConfig(cacheNames = {FORM_CONFIG_CACHE_NAME})
public interface AppFormConfigRepository extends JpaRepository<AppFormConfigEntity, String> {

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
  <S extends AppFormConfigEntity> S save(@NonNull S entity);

  Optional<AppFormConfigEntity> findByAppId(String appId);

  @Query(
      value =
          "SELECT NEW"
              + " cn.tolim.brainid.communal.entity.app.po.AppFormConfigPO(fc,a.code,a.name,a.template,a.clientId,a.clientSecret,a.initLoginUrl,a.authorizationType,a.enabled,a.configured)"
              + " FROM AppEntity a INNER JOIN AppFormConfigEntity fc ON a.id = fc.appId WHERE a.id"
              + " =:appId")
  AppFormConfigPO getByAppId(String appId);

  @Query(
      value =
          "SELECT NEW"
              + " cn.tolim.brainid.communal.entity.app.po.AppFormConfigPO(fc,a.code,a.name,a.template,a.clientId,a.clientSecret,a.initLoginUrl,a.authorizationType,a.enabled,a.configured)"
              + " FROM AppEntity a INNER JOIN AppFormConfigEntity fc ON a.id = fc.appId WHERE"
              + " a.clientId =:clientId")
  AppFormConfigPO getByClientId(String clientId);

  @Query(
      value =
          "SELECT NEW"
              + " cn.tolim.brainid.communal.entity.app.po.AppFormConfigPO(fc,a.code,a.name,a.template,a.clientId,a.clientSecret,a.initLoginUrl,a.authorizationType,a.enabled,a.configured)"
              + " FROM AppEntity a INNER JOIN AppFormConfigEntity fc ON a.id = fc.appId WHERE"
              + " a.code =:appCode")
  AppFormConfigPO findByAppCode(String appCode);
}
