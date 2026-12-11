package cn.tolim.brainid.mgt.service.account.impl;

import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.UserGroupEntity;
import cn.tolim.brainid.communal.entity.account.UserGroupMemberEntity;
import cn.tolim.brainid.communal.entity.account.po.UserPO;
import cn.tolim.brainid.communal.entity.account.query.UserGroupMemberListQuery;
import cn.tolim.brainid.communal.exception.UserGroupExistUserException;
import cn.tolim.brainid.communal.exception.UserGroupNotExistException;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.mgt.converter.account.UserGroupConverter;
import cn.tolim.brainid.mgt.pojo.query.account.UserGroupListQuery;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupMemberListResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserGroupCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserGroupUpdateParam;
import cn.tolim.brainid.mgt.service.account.UserGroupService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.util.BeanUtils;
import com.google.common.collect.Lists;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@AllArgsConstructor
public class UserGroupServiceImpl implements UserGroupService {

  @Override
  public Page<UserGroupListResult> getUserGroupList(PageModel page, UserGroupListQuery query) {

    Specification<UserGroupEntity> specification =
        userGroupConverter.queryUserGroupListParamConvertToSpecification(query);

    org.springframework.data.domain.Page<UserGroupEntity> list =
        userGroupRepository.findAll(
            specification, PageRequest.of(page.getCurrent(), page.getPageSize()));
    return userGroupConverter.userGroupEntityConvertToUserGroupResult(list);
  }

  @Override
  public Boolean createUserGroup(UserGroupCreateParam param) {
    UserGroupEntity entity = userGroupConverter.userGroupCreateParamConvertToEntity(param);
    userGroupRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getName())
            .type(TargetType.USER_GROUP)
            .build());
    return true;
  }

  @Override
  public Boolean updateUserGroup(UserGroupUpdateParam param) {
    UserGroupEntity entity = userGroupConverter.userGroupUpdateParamConvertToEntity(param);
    UserGroupEntity details = getUserGroup(param.getId());
    BeanUtils.merge(entity, details, LAST_MODIFIED_TIME, LAST_MODIFIED_BY);
    userGroupRepository.save(details);
    AuditContext.setTarget(
        Target.builder()
            .id(details.getId())
            .name(entity.getName())
            .type(TargetType.USER_GROUP)
            .build());
    return true;
  }

  @Override
  public Boolean deleteUserGroup(String id) {
    Optional<UserGroupEntity> optional = userGroupRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.user_group.delete_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new UserGroupNotExistException(AuditContext.getContent());
    }

    Long count = getUserGroupMemberCount(id);
    if (count > 0) {
      AuditContext.setContent(
          Messages.get("error.mgt.user_group.delete_contains_users"));
      log.warn(AuditContext.getContent());
      throw new UserGroupExistUserException(AuditContext.getContent());
    }
    userGroupRepository.deleteById(id);
    AuditContext.setTarget(
        Target.builder().id(id).name(optional.get().getName()).type(TargetType.USER_GROUP).build());
    return true;
  }

  @Override
  public Page<UserGroupMemberListResult> getUserGroupMemberList(
      PageModel model, UserGroupMemberListQuery query) {
    org.springframework.data.domain.Page<UserPO> page =
        userGroupMemberRepository.getUserGroupMemberList(
            query, PageRequest.of(model.getCurrent(), model.getPageSize()));
    return userGroupConverter.userPoConvertToGroupMemberListResult(page);
  }

  @Override
  public Boolean removeMember(String id, String userId) {

    userGroupMemberRepository.deleteByGroupIdAndUserId(id, userId);
    AuditContext.setTarget(
        Target.builder().id(userId).name("").type(TargetType.USER).build(),
        Target.builder().id(id).name("").type(TargetType.USER_GROUP).build());
    return true;
  }

  @Override
  public Boolean addMember(String groupId, String[] userIds) {
    Optional<UserGroupEntity> optional = userGroupRepository.findById(groupId);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.user_group.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    List<UserGroupMemberEntity> list = new ArrayList<>();
    Lists.newArrayList(userIds)
        .forEach(id -> {
          UserGroupMemberEntity member = new UserGroupMemberEntity();
          member.setGroupId(groupId);
          member.setUserId(id);
          list.add(member);
        });

    userGroupMemberRepository.saveAll(list);
    List<Target> targets;
    CompletableFuture<List<Target>> future =
        CompletableFuture.supplyAsync(() ->
            new ArrayList<>(
                Arrays.stream(userIds)
                    .map(i -> {
                      Optional<UserEntity> userEntityOptional = userRepository.findById(i);
                      return userEntityOptional
                          .map(userEntity ->
                              Target.builder()
                                  .id(i)
                                  .name(userEntity.getFullName())
                                  .type(TargetType.USER)
                                  .build())
                          .orElse(null);
                    })
                    .toList()));
    try {

      targets = future.get();
    } catch (InterruptedException | ExecutionException e) {

      return false;
    }
    targets.add(
        Target.builder()
            .id(groupId)
            .name(optional.get().getName())
            .type(TargetType.USER_GROUP)
            .build());
    AuditContext.setTarget(targets);
    return true;
  }

  @Override
  public UserGroupEntity getUserGroup(String id) {
    return userGroupRepository.findById(id).orElse(null);
  }

  @Override
  public Boolean batchRemoveMember(String id, List<String> userIds) {
    Optional<UserGroupEntity> optional = userGroupRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.user_group.operation_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    userIds.forEach(userId -> userGroupMemberRepository.deleteByGroupIdAndUserId(id, userId));
    List<Target> targets;
    CompletableFuture<List<Target>> future =
        CompletableFuture.supplyAsync(() ->
            new ArrayList<>(
                userIds.stream()
                    .map(i -> {
                      Optional<UserEntity> userEntityOptional = userRepository.findById(i);
                      return userEntityOptional
                          .map(userEntity ->
                              Target.builder()
                                  .id(i)
                                  .name(userEntity.getFullName())
                                  .type(TargetType.USER)
                                  .build())
                          .orElse(null);
                    })
                    .toList()));
    try {

      targets = future.get();
    } catch (InterruptedException | ExecutionException e) {

      return false;
    }
    targets.add(
        Target.builder().id(id).name(optional.get().getName()).type(TargetType.USER_GROUP).build());
    AuditContext.setTarget(targets);
    return true;
  }

  @Override
  public Long getUserGroupMemberCount(String groupId) {
    return userGroupMemberRepository.count(
        Example.of(new UserGroupMemberEntity().setGroupId(groupId)));
  }

  private final UserGroupConverter userGroupConverter;

  private final UserGroupRepository userGroupRepository;

  private final UserGroupMemberRepository userGroupMemberRepository;

  private final UserRepository userRepository;
}
