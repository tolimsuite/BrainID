package cn.tolim.brainid.communal.repository.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_GROUP_CACHE_NAME_PREFIX;

import cn.tolim.brainid.communal.entity.app.AppGroupEntity;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
@CacheConfig(cacheNames = {APP_GROUP_CACHE_NAME_PREFIX})
public interface AppGroupRepository
    extends JpaRepository<AppGroupEntity, String>, AppGroupRepositoryCustomized {

  @NonNull
  @Override
  @CacheEvict(allEntries = true)
  <S extends AppGroupEntity> S save(@NonNull S entity);

  @Override
  @CacheEvict(allEntries = true)
  void deleteById(@NonNull String id);

  @NonNull
  @Override
  Optional<AppGroupEntity> findById(@NonNull String id);

  @Query(value = "FROM AppGroupEntity")
  List<AppGroupEntity> getAppGroupList();

  Optional<AppGroupEntity> findByCode(@Param("code") String code);

  boolean existsByCode(String code);
}
