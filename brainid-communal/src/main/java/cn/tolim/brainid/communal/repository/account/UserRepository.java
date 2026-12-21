package cn.tolim.brainid.communal.repository.account;

import static cn.tolim.brainid.communal.constant.AccountConstants.USER_CACHE_NAME;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import java.time.LocalDateTime;
import java.util.Collection;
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
@CacheConfig(cacheNames = {USER_CACHE_NAME})
public interface UserRepository
    extends JpaRepository<UserEntity, String>,
        JpaSpecificationExecutor<UserEntity>,
        UserRepositoryCustomized {

  @NonNull
  @Override
  @Cacheable(key = "#p0", unless = "#result==null")
  Optional<UserEntity> findById(@NonNull @Param(value = "id") String id);

  @Override
  @CacheEvict(allEntries = true)
  void deleteById(@NonNull String id);

  @Override
  @CacheEvict(allEntries = true)
  void deleteAllById(@NonNull Iterable<? extends String> ids);

  @Override
  @CacheEvict(allEntries = true)
  <S extends UserEntity> S save(@NonNull S entity);

  Optional<UserEntity> findByUsername(String username);

  Optional<UserEntity> findByPhone(String phone);

  Optional<UserEntity> findByEmail(String email);

  Optional<UserEntity> findByExternalId(String id);

  List<UserEntity> findByExternalIdIn(Collection<String> ids);

  Optional<UserEntity> findByIdentitySourceIdAndExternalId(
      String identitySourceId, String externalId);

  List<UserEntity> findByIdentitySourceIdAndExternalIdIn(
      String identitySourceId, Collection<String> externalIds);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(
      value =
          "update UserEntity set password =:password,lastUpdatePasswordTime ="
              + " :lastUpdatePasswordTime where id=:id")
  Integer updatePassword(
      @Param(value = "id") String id,
      @Param(value = "password") String password,
      @Param(value = "lastUpdatePasswordTime") LocalDateTime lastUpdatePasswordTime);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "UPDATE UserEntity SET email=:email, emailVerified=true WHERE id=:id")
  Integer updateByIdAndEmail(@Param(value = "id") String id, @Param(value = "email") String email);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(
      value =
          "UPDATE UserEntity SET phone=:phone, phoneAreaCode=:phoneAreaCode,"
              + " phoneVerified=true WHERE id=:id")
  Integer updateByIdAndPhone(
      @Param(value = "id") String id,
      @Param(value = "phone") String phone,
      @Param(value = "phoneAreaCode") String phoneAreaCode);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(value = "update UserEntity set status=:status where id=:id")
  Integer updateUserStatus(
      @Param(value = "id") String id, @Param(value = "status") UserStatus status);

  @Query(value = "FROM UserEntity WHERE expireDate <= CURRENT_DATE and status != 'expired_locked'")
  List<UserEntity> findExpireUser();

  List<UserEntity> findAllByUsernameIn(@Param("usernames") Collection<String> usernames);

  List<UserEntity> findAllByPhoneIn(@Param("phones") Collection<String> phones);

  List<UserEntity> findAllByEmailIn(@Param("emails") Collection<String> emails);

  List<UserEntity> findAllByStatusIn(Collection<UserStatus> status);

  List<UserEntity> findAllByStatus(UserStatus status);

  List<UserEntity> findAllByStatusAndUpdateTimeBefore(UserStatus status, LocalDateTime updateTime);

  List<UserEntity> findAllByStatusAndLastUpdatePasswordTimeBefore(
      UserStatus status, LocalDateTime lastUpdatePasswordTime);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(
      """
          update UserEntity set status = :enabled
          where status = :locked and updateTime < :lockedBefore
          """)
  int unlockLockedUsers(
      @Param("enabled") UserStatus enabled,
      @Param("locked") UserStatus locked,
      @Param("lockedBefore") LocalDateTime lockedBefore);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(
      """
          update UserEntity set status = :expiredLocked
          where expireDate <= CURRENT_DATE and status <> :expiredLocked
          """)
  int lockExpiredUsers(@Param("expiredLocked") UserStatus expiredLocked);

  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @CacheEvict(allEntries = true)
  @Query(
      """
          update UserEntity set status = :passwordExpiredLocked
          where status = :expiredLocked
            and lastUpdatePasswordTime is not null
            and lastUpdatePasswordTime < :cutoff
          """)
  int lockPasswordExpiredUsers(
      @Param("expiredLocked") UserStatus expiredLocked,
      @Param("passwordExpiredLocked") UserStatus passwordExpiredLocked,
      @Param("cutoff") LocalDateTime cutoff);

  List<UserEntity> findAllByIdNotInAndDataOrigin(Collection<String> ids, String dataOrigin);

  List<UserEntity> findAllByIdentitySourceId(String identitySourceId);

  @CacheEvict(allEntries = true)
  @Transactional(rollbackFor = Exception.class)
  @Modifying
  @Query(
      value =
          "UPDATE UserEntity SET authTotal = (COALESCE(authTotal,0) +1),lastAuthIp ="
              + " :ip,lastAuthTime = :loginTime WHERE id = :id")
  void updateAuthSucceedInfo(
      @Param("id") String id, @Param("ip") String ip, @Param("loginTime") LocalDateTime loginTime);

  Long countByStatus(UserStatus status);

  List<UserEntity> findByFullNameLike(String fullName);
}
