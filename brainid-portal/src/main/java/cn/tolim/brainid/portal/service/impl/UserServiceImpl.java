package cn.tolim.brainid.portal.service.impl;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserGroupMemberEntity;
import cn.tolim.brainid.communal.entity.account.po.OrganizationPO;
import cn.tolim.brainid.communal.entity.app.po.AppPO;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.portal.service.UserService;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.Application;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

@Service
public class UserServiceImpl implements UserService {

  private final Logger logger = LoggerFactory.getLogger(UserServiceImpl.class);

  @Override
  public UserDetails getUserDetails(String userId) {
    Optional<UserEntity> optional = userRepository.findById(userId);
    return optional.map(this::getUserDetails).orElse(null);
  }

  @Override
  public UserDetails getUserDetails(UserEntity user) {
    UserDetails details = user.toUserDetails(Set.of());
    Set<String> subjectIds = new HashSet<>();
    subjectIds.add(user.getId());
    List<UserGroupMemberEntity> memberships = userGroupMemberRepository.findByUserId(user.getId());
    memberships.forEach(member -> subjectIds.add(member.getGroupId()));
    List<OrganizationPO> organizations = organizationRepository.getOrganizationList(user.getId());
    organizations.stream()
        .filter(OrganizationPO::getEnabled)
        .forEach(organization -> subjectIds.add(organization.getId()));
    List<AppPO> appList = appRepository.getAppList(new ArrayList<>(subjectIds));
    details.setApplications(
        appList.stream()
            .map(app -> new Application(app.getId(), app.getCode(), app.getName(), app.getGroup()))
            .toList());
    return details;
  }

  @Override
  public Optional<UserEntity> findByUsernameOrPhoneOrEmail(String keyword) {
    StopWatch stopWatch = new StopWatch();
    stopWatch.start();
    CompletableFuture<Optional<UserEntity>> findByUsernameFuture =
        CompletableFuture.supplyAsync(() -> userRepository.findByUsername(keyword));
    CompletableFuture<Optional<UserEntity>> findByPhoneFuture =
        CompletableFuture.supplyAsync(() -> userRepository.findByPhone(keyword));
    CompletableFuture<Optional<UserEntity>> findByEmailFuture =
        CompletableFuture.supplyAsync(() -> userRepository.findByEmail(keyword));
    CompletableFuture<Optional<UserEntity>> combinedFuture =
        CompletableFuture.allOf(findByUsernameFuture, findByPhoneFuture, findByEmailFuture)
            .thenApply(ignored -> {
              try {
                if (findByUsernameFuture.get().isPresent()) {
                  return findByUsernameFuture.get();
                }
                if (findByPhoneFuture.get().isPresent()) {
                  return findByPhoneFuture.get();
                }
                return findByEmailFuture.get();
              } catch (InterruptedException | ExecutionException e) {
                Thread.currentThread().interrupt();
                return Optional.empty();
              }
            });
    try {
      return combinedFuture.get();
    } catch (InterruptedException | ExecutionException e) {
      Thread.currentThread().interrupt();
      return Optional.empty();
    } finally {
      stopWatch.stop();
      logger.info(
          Messages.get("log.portal.user.lookup_time", stopWatch.getTotalTimeMillis()));
    }
  }

  private final UserRepository userRepository;

  private final UserGroupMemberRepository userGroupMemberRepository;

  private final OrganizationRepository organizationRepository;

  private final AppRepository appRepository;

  public UserServiceImpl(
      UserRepository userRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      OrganizationRepository organizationRepository,
      AppRepository appRepository) {
    this.userRepository = userRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.organizationRepository = organizationRepository;
    this.appRepository = appRepository;
  }
}
