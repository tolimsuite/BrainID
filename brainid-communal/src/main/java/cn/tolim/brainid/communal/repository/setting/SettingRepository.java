package cn.tolim.brainid.communal.repository.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_CACHE_NAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.List;
import java.util.Objects;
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
@CacheConfig(cacheNames = {SETTING_CACHE_NAME})
public interface SettingRepository extends JpaRepository<SettingEntity, String> {

  @Cacheable(key = "#p0", unless = "#result==null")
  SettingEntity findByName(String name);

  List<SettingEntity> findByNameLike(String name);

  List<SettingEntity> findByNameIn(List<String> names);

  @Override
  @CacheEvict(allEntries = true)
  void deleteById(@NonNull String id);

  @Override
  @CacheEvict(allEntries = true)
  void deleteAll();

  @Modifying
  @CacheEvict(allEntries = true)
  @Transactional(rollbackFor = Exception.class)
  void deleteByName(@Param("name") String name);

  default Boolean save(List<SettingEntity> list) {
    for (SettingEntity setting : list) {
      SettingEntity type = getSelf().findByName(setting.getName());
      if (Objects.isNull(type)) {
        save(setting);
        continue;
      }
      BeanUtils.merge(setting, type, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
      save(type);
    }
    return true;
  }

  @NonNull
  @Override
  @CacheEvict(allEntries = true)
  <S extends SettingEntity> S save(@NonNull S entity);

  default SettingRepository getSelf() {
    return ApplicationContextHelp.getBean(SettingRepository.class);
  }
}
