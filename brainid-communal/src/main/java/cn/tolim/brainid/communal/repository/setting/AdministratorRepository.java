package cn.tolim.brainid.communal.repository.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.ADMIN_CACHE_NAME;

import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import java.time.LocalDateTime;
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
@CacheConfig(cacheNames = {ADMIN_CACHE_NAME})
public interface AdministratorRepository
    extends JpaRepository<AdministratorEntity, String>,
        JpaSpecificationExecutor<AdministratorEntity> {

  @NonNull
  @Override
  @Cacheable
  Optional<AdministratorEntity> findById(@NonNull @Param(value = "id") String id);

  @Override
  @CacheEvict(allEntries = true)
  void deleteById(@NonNull String id);

  @Override
  @CacheEvict(allEntries = true)
  void deleteAllById(@NonNull Iterable<? extends String> ids);

  @Override
  @CacheEvict(allEntries = true)
  <S extends AdministratorEntity> S save(@NonNull S entity);

  Optional<AdministratorEntity> findByUsername(String username);

  Optional<AdministratorEntity> findByPhone(String phone);

  Optional<AdministratorEntity> findByEmail(String email);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE AdministratorEntity set status = :status where id = :id")
  void updateStatus(@Param(value = "id") String id, @Param(value = "status") UserStatus status);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(
      value =
          "update AdministratorEntity set password =:password, lastUpdatePasswordTime ="
              + " :lastUpdatePasswordTime where id=:id")
  Integer updatePassword(
      @Param(value = "id") String id,
      @Param(value = "password") String password,
      @Param(value = "lastUpdatePasswordTime") LocalDateTime lastUpdatePasswordTime);

  @CacheEvict(allEntries = true)
  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @Query(
      value =
          "UPDATE AdministratorEntity SET authTotal = (COALESCE(authTotal,0) +1),lastAuthIp ="
              + " :ip,lastAuthTime = :loginTime WHERE id = :id")
  void updateAuthSucceedInfo(
      @Param("id") String id, @Param("ip") String ip, @Param("loginTime") LocalDateTime loginTime);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE AdministratorEntity SET email =:email WHERE id=:id")
  Integer updateByIdAndEmail(@Param(value = "id") String id, @Param(value = "email") String email);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE AdministratorEntity set phone =:phone where id=:id")
  Integer updateByIdAndPhone(@Param(value = "id") String id, @Param(value = "phone") String phone);
}
