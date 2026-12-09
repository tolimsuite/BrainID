package cn.tolim.brainid.communal.repository.authentication;

import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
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
@CacheConfig(cacheNames = "idp")
public interface IdentityProviderRepository
    extends JpaRepository<IdentityProviderEntity, String>,
        JpaSpecificationExecutor<IdentityProviderEntity> {

  List<IdentityProviderEntity> findByType(String type);

  List<IdentityProviderEntity> findByEnabledIsTrueAndDisplayedIsTrue();

  List<IdentityProviderEntity> findByEnabledIsTrue();

  @NonNull
  @Override
  @CacheEvict(allEntries = true)
  <S extends IdentityProviderEntity> S save(@NonNull S entity);

  @Override
  @CacheEvict(allEntries = true)
  void deleteById(@NonNull String id);

  @NonNull
  @Override
  @Cacheable(key = "#a0")
  Optional<IdentityProviderEntity> findById(@NonNull @Param(value = "id") String id);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE IdentityProviderEntity SET enabled=:enabled where id=:id")
  Integer updateIdentityProviderStatus(
      @Param(value = "id") String id, @Param(value = "enabled") Boolean enabled);

  @Cacheable(key = "#a0", unless = "#result == null")
  Optional<IdentityProviderEntity> findByIdAndEnabledIsTrue(String id);

  @Cacheable(key = "#a0", unless = "#result == null")
  Optional<IdentityProviderEntity> findByCodeAndEnabledIsTrue(String code);
}
