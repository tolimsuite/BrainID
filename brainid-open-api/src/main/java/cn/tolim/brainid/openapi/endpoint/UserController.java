package cn.tolim.brainid.openapi.endpoint;

import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.USER_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.openapi.common.OpenApiResponse;
import cn.tolim.brainid.openapi.pojo.result.UserListResult;
import cn.tolim.brainid.openapi.pojo.result.UserResult;
import cn.tolim.brainid.openapi.pojo.save.UserCreateParam;
import cn.tolim.brainid.openapi.pojo.update.UserUpdateParam;
import cn.tolim.brainid.openapi.service.UserService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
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
  public OpenApiResponse<Page<UserListResult>> getUserList(
      PageModel page, @Validated UserListQuery query) {
    return OpenApiResponse.success((userService.getUserList(page, query)));
  }

  @Operation(summary = "Get user")
  @GetMapping(value = "/{id}")
  public OpenApiResponse<UserResult> getUser(@PathVariable(value = "id") String id) {
    return OpenApiResponse.success(userService.getUser(id));
  }

  @Operation(summary = "Get user ID", description = "Exactly one parameter is required")
  @GetMapping(value = "/user_id")
  public OpenApiResponse<String> getUserIdByParams(
      @RequestParam(required = false) String externalId,
      @RequestParam(required = false) String phoneNumber,
      @RequestParam(required = false) String email,
      @RequestParam(required = false) String username) {
    return OpenApiResponse.success(
        userService.getUserIdByParams(externalId, phoneNumber, email, username));
  }

  @Lock
  @Preview
  @Operation(summary = "Create user")
  @Audit(type = EventType.CREATE_USER)
  @PostMapping(value = "/create")
  public OpenApiResponse<Void> createUser(@RequestBody @Validated UserCreateParam param) {
    userService.createUser(param);
    return OpenApiResponse.success();
  }

  @Lock
  @Preview
  @Operation(summary = "Update user")
  @Audit(type = EventType.UPDATE_USER)
  @PutMapping(value = "/update")
  public OpenApiResponse<Void> updateUser(@RequestBody @Validated UserUpdateParam param) {
    userService.updateUser(param);
    return OpenApiResponse.success();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete user")
  @Audit(type = EventType.DELETE_USER)
  @DeleteMapping(value = "/delete/{id}")
  public OpenApiResponse<Void> deleteUser(@PathVariable(value = "id") String id) {
    userService.deleteUser(id);
    return OpenApiResponse.success();
  }

  @Operation(summary = "Enable user")
  @Audit(type = EventType.ENABLE_USER)
  @PutMapping(value = "/enable/{id}")
  public OpenApiResponse<Void> enableUser(@PathVariable(value = "id") String id) {
    userService.changeUserStatus(id, UserStatus.ENABLED);
    return OpenApiResponse.success();
  }

  @Lock
  @Preview
  @Operation(summary = "Disable user")
  @Audit(type = EventType.DISABLE_USER)
  @PutMapping(value = "/disable/{id}")
  public OpenApiResponse<Void> disableUser(@PathVariable(value = "id") String id) {
    userService.changeUserStatus(id, UserStatus.DISABLED);
    return OpenApiResponse.success();
  }

  private final UserService userService;
}
