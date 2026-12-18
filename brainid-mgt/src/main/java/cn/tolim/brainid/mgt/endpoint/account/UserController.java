package cn.tolim.brainid.mgt.endpoint.account;

import static cn.tolim.brainid.communal.constant.AccountConstants.USER_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.entity.account.query.UserListNotInGroupQuery;
import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import cn.tolim.brainid.communal.enums.CheckValidityType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.mgt.pojo.result.account.*;
import cn.tolim.brainid.mgt.pojo.result.app.UserIdpBindListResult;
import cn.tolim.brainid.mgt.pojo.save.account.UserCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.ResetPasswordParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserMergeParam;
import cn.tolim.brainid.mgt.pojo.update.account.UserUpdateParam;
import cn.tolim.brainid.mgt.service.account.UserService;
import cn.tolim.brainid.mgt.service.account.UserMergeService;
import cn.tolim.brainid.mgt.service.app.UserIdpBindService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "User management")
@RestController
@AllArgsConstructor
@RequestMapping(value = USER_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class UserController {

  @Operation(summary = "Get user list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<UserListResult>> getUserList(
      @Valid PageModel page, @Validated UserListQuery query) {
    return ApiRestResult.<Page<UserListResult>>builder()
        .result(userService.getUserList(page, query))
        .build();
  }

  @Operation(summary = "Get users not in the specified user group")
  @GetMapping(value = "/notin_group_list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<UserListResult>> getUserListNotInGroup(
      @Valid PageModel model, @Validated UserListNotInGroupQuery query) {
    return ApiRestResult.<Page<UserListResult>>builder()
        .result(userService.getUserListNotInGroup(model, query))
        .build();
  }

  @Lock
  @Operation(summary = "Create User")
  @Audit(type = EventType.CREATE_USER)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> createUser(@RequestBody @Validated UserCreateParam param) {
    return ApiRestResult.<Boolean>builder().result(userService.createUser(param)).build();
  }

  @Lock
  @Operation(summary = "Update User")
  @Audit(type = EventType.UPDATE_USER)
  @PutMapping(value = "/update")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateUser(@RequestBody @Validated UserUpdateParam param) {
    return ApiRestResult.<Boolean>builder().result(userService.updateUser(param)).build();
  }

  @Lock
  @Operation(summary = "Delete User")
  @Audit(type = EventType.DELETE_USER)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteUser(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder().result(userService.deleteUser(id)).build();
  }

  @Lock
  @Operation(summary = "Batch delete User")
  @Audit(type = EventType.DELETE_USER)
  @DeleteMapping(value = "/batch_delete")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> batchDeleteUser(String[] ids) {
    return ApiRestResult.<Boolean>builder().result(userService.batchDeleteUser(ids)).build();
  }

  @Lock
  @Operation(summary = "Merge User")
  @Audit(type = EventType.MERGE_USER)
  @PostMapping(value = "/merge")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> mergeUser(@RequestBody @Validated UserMergeParam param) {
    return ApiRestResult.<Boolean>builder().result(userMergeService.mergeUser(param)).build();
  }

  @Operation(summary = "Get user details")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  @GetMapping(value = "/get/{id}")
  public ApiRestResult<UserResult> getUser(@PathVariable(value = "id") String id) {
    return ApiRestResult.<UserResult>builder().result(userService.getUser(id)).build();
  }

  @Validated
  @Operation(summary = "Batch get user details")
  @GetMapping(value = "/batch_get")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<BatchUserResult>> batchGetUser(
      @RequestParam(value = "ids", required = false) @NotNull(message = "{validation.mgt.user_id.required}")
          List<String> ids) {
    List<BatchUserResult> result = userService.batchGetUser(ids.stream().toList());
    return ApiRestResult.<List<BatchUserResult>>builder().result(result).build();
  }

  @Operation(summary = "Enable User")
  @Audit(type = EventType.ENABLE_USER)
  @PutMapping(value = "/enable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> enableUser(@PathVariable(value = "id") String id) {
    Boolean result = userService.changeUserStatus(id, UserStatus.ENABLED);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Operation(summary = "Disable User")
  @Audit(type = EventType.DISABLE_USER)
  @PutMapping(value = "/disable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableUser(@PathVariable(value = "id") String id) {
    Boolean result = userService.changeUserStatus(id, UserStatus.DISABLED);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Operation(summary = "Reset user password")
  @Audit(type = EventType.MODIFY_USER_PASSWORD)
  @PutMapping(value = "/reset_password")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> resetUserPassword(
      @Validated @RequestBody ResetPasswordParam param) {
    return ApiRestResult.<Boolean>builder().result(userService.resetUserPassword(param)).build();
  }

  @Lock
  @Operation(summary = "Unlock user")
  @Audit(type = EventType.UNLOCK_USER)
  @PutMapping(value = "/unlock/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> unlockUser(@PathVariable(value = "id") String id) {
    Boolean result = userService.changeUserStatus(id, UserStatus.ENABLED);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Operation(summary = "Parameter validation")
  @GetMapping(value = "/param_check")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> userParamCheck(
      @Parameter(description = "Validation type")
          @NotNull(message = "{validation.mgt.validation_type.required}")
          CheckValidityType type,
      @Parameter(description = "Value") @NotEmpty(message = "{validation.mgt.verification_value.required}")
          String value,
      @Parameter(description = "ID") String id) {
    Boolean result = userService.userParamCheck(type, value, id);

    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Operation(description = "Query user login audit list")
  @GetMapping(value = "/login_audit/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<UserLoginAuditListResult>> getUserLoginAuditList(
      @Parameter(description = "ID")
          @RequestParam(value = "userId", required = false)
          @NotNull(message = "{validation.mgt.user_id.required}")
          String id,
      @Valid PageModel pageModel) {
    Page<UserLoginAuditListResult> list = userService.findUserLoginAuditList(id, pageModel);
    return ApiRestResult.ok(list);
  }

  @Operation(summary = "Query user identity provider bindings")
  @GetMapping(value = "/idp_bind")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<UserIdpBindListResult>> getUserIdpBindList(
      @Validated
          @RequestParam(value = "userId", required = false)
          @Parameter(description = "ID")
          @NotBlank(message = "{validation.mgt.user_id.required}")
          String userId) {
    return ApiRestResult.<List<UserIdpBindListResult>>builder()
        .result(userIdpBindService.getUserIdpBindList(userId))
        .build();
  }

  @Lock
  @Operation(summary = "Delete user identity provider binding")
  @Audit(type = EventType.DELETE_USER_IDP_BIND)
  @DeleteMapping(value = "/unbind_idp")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> unbindUserIdp(
      @Validated
          @RequestParam(value = "id", required = false)
          @Parameter(description = "ID")
          @NotBlank(message = "{validation.mgt.binding_id.required}")
          String id) {
    return ApiRestResult.<Boolean>builder()
        .result(userIdpBindService.unbindUserIdpBind(id))
        .build();
  }

  @PostMapping("/otp")
  @Lock(namespaces = "otp")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ResponseEntity<ApiRestResult<Boolean>> send(@Validated SendOptRequest request) {
    otpContextHelp.sendOtp(request.getTarget(), request.getType(), request.getChannel());
    return ResponseEntity.ok(ApiRestResult.ok());
  }

  @Data
  public static class SendOptRequest implements Serializable {

    @Parameter(description = "type")
    @NotNull(message = "{validation.mgt.send_scenario.required}")
    private String type;

    @Parameter(description = "channel")
    @NotNull(message = "{validation.mgt.message_channel.required}")
    private MessageNoticeChannel channel;

    @Parameter(description = "target")
    private String target;
  }

  private final UserService userService;

  private final UserMergeService userMergeService;

  private final OtpContextHelp otpContextHelp;

  private final UserIdpBindService userIdpBindService;
}
