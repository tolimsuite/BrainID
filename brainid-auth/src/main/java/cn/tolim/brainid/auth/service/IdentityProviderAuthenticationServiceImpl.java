package cn.tolim.brainid.auth.service;

import cn.tolim.brainid.auth.converter.ThirdPartyUserConverter;
import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.authentication.core.exception.IdentityProviderNotExistException;
import cn.tolim.brainid.authentication.core.exception.UserBindIdentityProviderException;
import cn.tolim.brainid.communal.entity.account.ThirdPartyUserEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserIdpBindEntity;
import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.communal.exception.UserNotFoundException;
import cn.tolim.brainid.communal.repository.account.ThirdPartyUserRepository;
import cn.tolim.brainid.communal.repository.account.UserIdpRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.authentication.IdentityProviderRepository;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.exception.UserNotBoundException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Slf4j
@AllArgsConstructor
public class IdentityProviderAuthenticationServiceImpl
    implements IdentityProviderAuthenticationService {

  @Override
  public Boolean checkIdpUserIsExistBind(String openId, String providerId) {
    Optional<IdentityProviderEntity> source = identityProviderRepository.findById(providerId);
    if (source.isEmpty()) {
      throw new IdentityProviderNotExistException();
    }
    if (!source.get().getEnabled()) {
      throw new BrainIdException(Messages.get("error.portal.idp.disabled"));
    }
    Optional<UserIdpBindPO> authnBind = userIdpRepository.findByIdpIdAndOpenId(providerId, openId);
    return authnBind.isPresent();
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean bindUserIdp(
      String accountId, IdentityProviderUserDetails identityProviderUserDetails) {

    Optional<ThirdPartyUserEntity> thirdPartyUserEntity =
        this.thirdPartyUserRepository.findByOpenIdAndIdpId(
            identityProviderUserDetails.getOpenId(), identityProviderUserDetails.getProviderId());
    ThirdPartyUserEntity saveThirdPartyUser =
        thirdPartyUserConverter.toThirdPartyUser(identityProviderUserDetails);
    if (thirdPartyUserEntity.isPresent()) {
      long existence = userIdpRepository.countByThirdPartyUser(thirdPartyUserEntity.get());
      if (existence > 0) {
        throw new UserBindIdentityProviderException(
            Messages.get("error.portal.idp.third_party_account_bound"),
            HttpStatus.INTERNAL_SERVER_ERROR);
      }
      ThirdPartyUserEntity thirdPartyUser = thirdPartyUserEntity.get();
      saveThirdPartyUser.setId(thirdPartyUser.getId());

      if (!thirdPartyUser.equals(saveThirdPartyUser)) {
        thirdPartyUserRepository.save(saveThirdPartyUser);
      }
    } else {
      thirdPartyUserRepository.save(saveThirdPartyUser);
    }

    UserIdpBindEntity userIdpBind = new UserIdpBindEntity();
    userIdpBind.setUserId(accountId);
    userIdpBind.setThirdPartyUser(saveThirdPartyUser);
    userIdpBind.setBindTime(LocalDateTime.now());
    userIdpRepository.save(userIdpBind);
    return true;
  }

  @Override
  public Boolean updateThirdPartyUser(
      IdentityProviderUserDetails identityProviderUserDetails, String providerId) {
    Optional<ThirdPartyUserEntity> thirdPartyUser =
        thirdPartyUserRepository.findByOpenIdAndIdpId(
            identityProviderUserDetails.getOpenId(), providerId);
    if (thirdPartyUser.isPresent()) {

      ThirdPartyUserEntity entity = thirdPartyUser.get();
      ThirdPartyUserEntity newThirdPartyUser =
          thirdPartyUserConverter.toThirdPartyUser(identityProviderUserDetails);
      newThirdPartyUser.setId(entity.getId());
      if (!entity.equals(newThirdPartyUser)) {
        thirdPartyUserRepository.save(newThirdPartyUser);
      }
      return Boolean.TRUE;
    }
    log.error(Messages.get("log.portal.idp.third_party_account_not_found", providerId));
    return Boolean.FALSE;
  }

  @Override
  public UserDetails getUserDetails(String openId, String providerId) {

    Collection<GrantedAuthority> authorities = new ArrayList<>();
    UserEntity user = getUser(openId, providerId);
    return user.toUserDetails(authorities);
  }

  private UserEntity getUser(String openId, String providerId) {
    Optional<UserIdpBindPO> optional = userIdpRepository.findByIdpIdAndOpenId(providerId, openId);
    if (optional.isEmpty()) {
      throw new UserNotBoundException(Messages.get("error.portal.idp.user_not_bound"));
    }
    UserIdpBindPO userIdpBind = optional.get();
    String userId = userIdpBind.getUserId();
    Optional<UserEntity> entity = userRepository.findById(userId);
    if (entity.isEmpty()) {
      throw new UserNotFoundException();
    }
    return entity.get();
  }

  private final UserRepository userRepository;

  private final IdentityProviderRepository identityProviderRepository;

  private final UserIdpRepository userIdpRepository;

  private final ThirdPartyUserRepository thirdPartyUserRepository;

  private final ThirdPartyUserConverter thirdPartyUserConverter;
}
