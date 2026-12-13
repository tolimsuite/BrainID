package cn.tolim.brainid.mgt.endpoint.account;

import static cn.tolim.brainid.communal.constant.AccountConstants.USER_GROUP_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.entity.account.UserGroupEntity;
import cn.tolim.brainid.communal.entity.account.query.UserGroupMemberListQuery;
import cn.tolim.brainid.mgt.converter.account.UserGroupConverter;
import cn.tolim.brainid.mgt.pojo.query.account.UserGroupListQuery;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupMemberListResult;
import cn.tolim.brainid.mgt.pojo.result.account.UserGroupResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserGroupCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserGroupUpdateParam;
import cn.tolim.brainid.mgt.service.account.UserGroupService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import com.google.common.collect.Lists;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@AllArgsConstructor
@Tag(name = "User group")
@RestController
@RequestMapping(value = USER_GROUP_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class UserGroupController {

  @Operation(summary = "Get user group list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<UserGroupListResult>> getUserGroupList(
      @Valid PageModel page, UserGroupListQuery query) {
    Page<UserGroupListResult> list = userGroupService.getUserGroupList(page, query);
    return ApiRestResult.<Page<UserGroupListResult>>builder().result(list).build();
  }

  @Lock
  @Operation(summary = "Create user group")
  @Audit(type = EventType.CREATE_USER_GROUP)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> createUserGroup(
      @RequestBody @Validated UserGroupCreateParam param) {
    return ApiRestResult.<Boolean>builder().result(userGroupService.createUserGroup(param)).build();
  }

  @Lock
  @Operation(summary = "Update user group")
  @Audit(type = EventType.UPDATE_USER_GROUP)
  @PutMapping(value = "/update")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateUserGroup(
      @RequestBody @Validated UserGroupUpdateParam param) {
    return ApiRestResult.<Boolean>builder().result(userGroupService.updateUserGroup(param)).build();
  }

  @Lock
  @Operation(summary = "Delete user group")
  @Audit(type = EventType.DELETE_USER_GROUP)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteUserGroup(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder().result(userGroupService.deleteUserGroup(id)).build();
  }

  @Operation(summary = "Get user group details")
  @GetMapping(value = "/get/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<UserGroupResult> getUserGroup(@PathVariable(value = "id") String id) {
    UserGroupEntity entity = userGroupService.getUserGroup(id);
    UserGroupResult result = userGroupConverter.entityConvertToUserGroupResult(entity);
    return ApiRestResult.<UserGroupResult>builder().result(result).build();
  }

  @Lock
  @Validated
  @Operation(summary = "Add user group member")
  @Audit(type = EventType.ADD_USER_GROUP_MEMBER)
  @PostMapping(value = "/add_member/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> addMember(
      @PathVariable(value = "id") String id,
      @NotNull(message = "{validation.mgt.member_id.required}") @Parameter(description = "Member ID")
          String[] userIds) {
    return ApiRestResult.<Boolean>builder().result(userGroupService.addMember(id, userIds)).build();
  }

  @Lock
  @Operation(summary = "Remove user group member")
  @Audit(type = EventType.REMOVE_USER_GROUP_MEMBER)
  @DeleteMapping(value = "/remove_member/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> removeMember(
      @PathVariable(value = "id") String id,
      @NotEmpty(message = "{validation.mgt.user_id.required}") @Parameter(description = "User ID list")
          String[] userIds) {
    return ApiRestResult.<Boolean>builder()
        .result(userGroupService.batchRemoveMember(id, Lists.newArrayList(userIds)))
        .build();
  }

  @Operation(summary = "Get user group members")
  @GetMapping(value = "/{id}/member_list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<UserGroupMemberListResult>> getUserGroupMemberList(
      @PathVariable(value = "id") String id,
      @Valid PageModel model,
      UserGroupMemberListQuery query) {
    query.setId(id);
    return ApiRestResult.<Page<UserGroupMemberListResult>>builder()
        .result(userGroupService.getUserGroupMemberList(model, query))
        .build();
  }

  private final UserGroupConverter userGroupConverter;

  private final UserGroupService userGroupService;
}
