package cn.tolim.brainid.mgt.service.account.impl;

import static cn.tolim.brainid.audit.enums.TargetType.USER;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserGroupMemberEntity;
import cn.tolim.brainid.communal.entity.account.UserHistoryPasswordEntity;
import cn.tolim.brainid.communal.entity.account.UserIdpBindEntity;
import cn.tolim.brainid.communal.entity.app.AppAccessPolicyEntity;
import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.enums.account.UserIdType;
import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserHistoryPasswordRepository;
import cn.tolim.brainid.communal.repository.account.UserIdpRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppAccessPolicyRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import cn.tolim.brainid.mgt.pojo.update.account.UserMergeParam;
import cn.tolim.brainid.mgt.service.account.UserMergeService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserMergeServiceImpl implements UserMergeService {

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean mergeUser(UserMergeParam param) {
    String sourceId = param.getSourceUserId();
    String targetId = param.getTargetUserId();
    if (StringUtils.equals(sourceId, targetId)) {
      throw new BrainIdException(Messages.get("error.mgt.user.merge_failed_same_account"));
    }

    UserEntity source =
        userRepository
            .findById(sourceId)
            .orElseThrow(
                () ->
                    new BrainIdException(
                        Messages.get("error.mgt.user.merge_failed_source_not_found")));
    UserEntity target =
        userRepository
            .findById(targetId)
            .orElseThrow(
                () ->
                    new BrainIdException(
                        Messages.get("error.mgt.user.merge_failed_target_not_found")));

    if (UserType.ADMIN.equals(source.getUserType())) {
      throw new BrainIdException(
          Messages.get("error.mgt.user.merge_failed_administrator"));
    }

    boolean sourceHasIdentity = hasIdentityLink(source);
    boolean targetHasIdentity = hasIdentityLink(target);
    if (sourceHasIdentity
        && targetHasIdentity
        && !StringUtils.equals(source.getIdentitySourceId(), target.getIdentitySourceId())) {
      throw new BrainIdException(
          Messages.get("error.mgt.user.merge_failed_identity_conflict"));
    }
    if (sourceHasIdentity
        && targetHasIdentity
        && !StringUtils.equals(source.getExternalId(), target.getExternalId())) {
      throw new BrainIdException(
          Messages.get("error.mgt.user.merge_failed_identity_conflict"));
    }

    AuditContext.setTarget(
        Target.builder().type(USER).id(targetId).name(target.getUsername()).build(),
        Target.builder().type(USER).id(sourceId).name(source.getUsername()).build());

    moveOrganizationMemberships(sourceId, targetId);
    moveUserGroupMemberships(sourceId, targetId);
    moveIdentityProviderBinds(sourceId, targetId);
    moveAppAccessPolicies(sourceId, targetId);
    moveAppAccounts(sourceId, targetId);
    movePasswordHistory(sourceId, targetId);
    mergeUserDetails(sourceId, targetId);

    String sourceEmail = source.getEmail();
    Boolean sourceEmailVerified = source.getEmailVerified();
    String sourcePhone = source.getPhone();
    String sourcePhoneAreaCode = source.getPhoneAreaCode();
    Boolean sourcePhoneVerified = source.getPhoneVerified();
    String sourceFullName = source.getFullName();
    String sourceNickName = source.getNickName();
    String sourceAvatar = source.getAvatar();
    String sourceIdentitySourceId = source.getIdentitySourceId();
    String sourceExternalId = source.getExternalId();
    String sourceDataOrigin = source.getDataOrigin();

    userRepository.deleteById(sourceId);
    userRepository.flush();

    if (StringUtils.isBlank(target.getEmail()) && StringUtils.isNotBlank(sourceEmail)) {
      target.setEmail(sourceEmail);
      target.setEmailVerified(Boolean.TRUE.equals(sourceEmailVerified));
    }
    if (StringUtils.isBlank(target.getPhone()) && StringUtils.isNotBlank(sourcePhone)) {
      target.setPhone(sourcePhone);
      target.setPhoneAreaCode(sourcePhoneAreaCode);
      target.setPhoneVerified(Boolean.TRUE.equals(sourcePhoneVerified));
    }
    if (StringUtils.isBlank(target.getFullName()) && StringUtils.isNotBlank(sourceFullName)) {
      target.setFullName(sourceFullName);
    }
    if (StringUtils.isBlank(target.getNickName()) && StringUtils.isNotBlank(sourceNickName)) {
      target.setNickName(sourceNickName);
    }
    if (StringUtils.isBlank(target.getAvatar()) && StringUtils.isNotBlank(sourceAvatar)) {
      target.setAvatar(sourceAvatar);
    }
    if (!targetHasIdentity && sourceHasIdentity) {
      target.setIdentitySourceId(sourceIdentitySourceId);
      target.setExternalId(sourceExternalId);
      if (StringUtils.isNotBlank(sourceDataOrigin)) {
        target.setDataOrigin(sourceDataOrigin);
      }
    }
    userRepository.save(target);
    ssoSessionManager.terminateUserSessions(source.getUsername());
    sessionRegistry
        .getAllSessions(source.getUsername(), false)
        .forEach(SessionInformation::expireNow);
    return Boolean.TRUE;
  }

  private boolean hasIdentityLink(UserEntity user) {
    return StringUtils.isNotBlank(user.getIdentitySourceId())
        || StringUtils.isNotBlank(user.getExternalId());
  }

  private void moveOrganizationMemberships(String sourceId, String targetId) {
    Set<String> targetOrgIds =
        organizationMemberRepository.findAllByUserId(targetId).stream()
            .map(OrganizationMemberEntity::getOrgId)
            .collect(Collectors.toSet());
    for (OrganizationMemberEntity membership :
        organizationMemberRepository.findAllByUserId(sourceId)) {
      if (targetOrgIds.contains(membership.getOrgId())) {
        organizationMemberRepository.delete(membership);
      } else {
        membership.setUserId(targetId);
        organizationMemberRepository.save(membership);
      }
    }
  }

  private void moveUserGroupMemberships(String sourceId, String targetId) {
    Set<String> targetGroupIds =
        userGroupMemberRepository.findByUserId(targetId).stream()
            .map(UserGroupMemberEntity::getGroupId)
            .collect(Collectors.toSet());
    for (UserGroupMemberEntity membership : userGroupMemberRepository.findByUserId(sourceId)) {
      if (targetGroupIds.contains(membership.getGroupId())) {
        userGroupMemberRepository.delete(membership);
      } else {
        membership.setUserId(targetId);
        userGroupMemberRepository.save(membership);
      }
    }
  }

  private void moveIdentityProviderBinds(String sourceId, String targetId) {
    Set<String> targetBindIds =
        userIdpRepository.findAllByUserId(targetId).stream()
            .map(UserIdpBindEntity::getThirdPartyUser)
            .filter(Objects::nonNull)
            .map(thirdPartyUser -> thirdPartyUser.getId())
            .collect(Collectors.toSet());
    for (UserIdpBindEntity bind : userIdpRepository.findAllByUserId(sourceId)) {
      String thirdPartyUserId =
          bind.getThirdPartyUser() == null ? null : bind.getThirdPartyUser().getId();
      if (thirdPartyUserId != null && targetBindIds.contains(thirdPartyUserId)) {
        userIdpRepository.delete(bind);
      } else {
        bind.setUserId(targetId);
        userIdpRepository.save(bind);
      }
    }
  }

  private void moveAppAccessPolicies(String sourceId, String targetId) {
    Set<String> targetAppIds =
        appAccessPolicyRepository
                .findAllBySubjectIdAndSubjectType(targetId, AppPolicySubjectType.USER)
                .stream()
            .map(AppAccessPolicyEntity::getAppId)
            .collect(Collectors.toSet());
    for (AppAccessPolicyEntity policy :
        appAccessPolicyRepository.findAllBySubjectIdAndSubjectType(
            sourceId, AppPolicySubjectType.USER)) {
      if (targetAppIds.contains(policy.getAppId())) {
        appAccessPolicyRepository.delete(policy);
      } else {
        policy.setSubjectId(targetId);
        appAccessPolicyRepository.save(policy);
      }
    }
  }

  private void moveAppAccounts(String sourceId, String targetId) {
    List<AppAccountEntity> targetAccounts = appAccountRepository.findAllByUserId(targetId);
    Set<String> targetAccountKeys = new HashSet<>();
    Set<String> targetDefaultAppIds = new HashSet<>();
    for (AppAccountEntity account : targetAccounts) {
      targetAccountKeys.add(appAccountKey(account));
      if (Boolean.TRUE.equals(account.getDefaulted())) {
        targetDefaultAppIds.add(account.getAppId());
      }
    }
    for (AppAccountEntity sourceAccount : appAccountRepository.findAllByUserId(sourceId)) {
      String key = appAccountKey(sourceAccount);
      if (targetAccountKeys.contains(key)) {
        appAccountRepository.delete(sourceAccount);
        continue;
      }
      if (Boolean.TRUE.equals(sourceAccount.getDefaulted())
          && targetDefaultAppIds.contains(sourceAccount.getAppId())) {
        sourceAccount.setDefaulted(null);
      }
      sourceAccount.setUserId(targetId);
      appAccountRepository.save(sourceAccount);
      targetAccountKeys.add(key);
      if (Boolean.TRUE.equals(sourceAccount.getDefaulted())) {
        targetDefaultAppIds.add(sourceAccount.getAppId());
      }
    }
  }

  private String appAccountKey(AppAccountEntity account) {
    return account.getAppId() + ":" + StringUtils.defaultString(account.getAccount());
  }

  private void movePasswordHistory(String sourceId, String targetId) {
    List<UserHistoryPasswordEntity> histories =
        userHistoryPasswordRepository.findAllByUserId(sourceId);
    histories.forEach(history -> history.setUserId(targetId));
    if (!histories.isEmpty()) {
      userHistoryPasswordRepository.saveAll(histories);
    }
  }

  private void mergeUserDetails(String sourceId, String targetId) {
    Optional<UserDetailEntity> sourceDetail = userDetailsRepository.findByUserId(sourceId);
    if (sourceDetail.isEmpty()) {
      return;
    }
    Optional<UserDetailEntity> targetDetail = userDetailsRepository.findByUserId(targetId);
    if (targetDetail.isEmpty()) {
      UserDetailEntity detail = sourceDetail.get();
      detail.setUserId(targetId);
      userDetailsRepository.save(detail);
      return;
    }

    UserDetailEntity source = sourceDetail.get();
    UserDetailEntity target = targetDetail.get();
    UserIdType idType = target.getIdType() == null ? source.getIdType() : target.getIdType();
    String idCard = StringUtils.isBlank(target.getIdCard()) ? source.getIdCard() : target.getIdCard();
    String website = StringUtils.isBlank(target.getWebsite()) ? source.getWebsite() : target.getWebsite();
    String address = StringUtils.isBlank(target.getAddress()) ? source.getAddress() : target.getAddress();
    userDetailsRepository.delete(source);
    userDetailsRepository.flush();
    target.setIdType(idType);
    target.setIdCard(idCard);
    target.setWebsite(website);
    target.setAddress(address);
    userDetailsRepository.save(target);
  }

  private final UserRepository userRepository;
  private final UserDetailRepository userDetailsRepository;
  private final OrganizationMemberRepository organizationMemberRepository;
  private final UserGroupMemberRepository userGroupMemberRepository;
  private final UserIdpRepository userIdpRepository;
  private final AppAccessPolicyRepository appAccessPolicyRepository;
  private final AppAccountRepository appAccountRepository;
  private final UserHistoryPasswordRepository userHistoryPasswordRepository;
  private final SessionRegistry sessionRegistry;
  private final SsoSessionManager ssoSessionManager;
}
