package cn.tolim.brainid.portal.endpoint;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_PATH;

import cn.tolim.brainid.application.core.AppAccount;
import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.portal.pojo.request.AppAccountRequest;
import cn.tolim.brainid.portal.service.AppAccountService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "App account")
@RestController
@AllArgsConstructor
@RequestMapping(value = APP_PATH + "/account", produces = MediaType.APPLICATION_JSON_VALUE)
public class AppAccountController {

  @Operation(summary = "Get current user app accounts")
  @GetMapping("/{appId}")
  public ApiRestResult<List<AppAccount>> getAppAccountList(@PathVariable String appId) {
    List<AppAccount> appAccounts = appAccountService.getAppAccountList(appId);
    return ApiRestResult.ok(appAccounts);
  }

  @Lock
  @Preview
  @Operation(summary = "Create app account")
  @Audit(type = EventType.ADD_APP_ACCOUNT)
  @PostMapping(value = "/create")
  public ApiRestResult<Boolean> createAppAccount(@RequestBody @Validated AppAccountRequest param) {
    return ApiRestResult.<Boolean>builder()
        .result(appAccountService.createAppAccount(param))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Set app account as default")
  @Audit(type = EventType.UPDATE_DEFAULT_APP_ACCOUNT)
  @PutMapping(value = "/activate_default/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateAppAccountSetDefault(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder()
        .result(appAccountService.updateAppAccountDefault(id, true))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Clear default app account")
  @Audit(type = EventType.UPDATE_DEFAULT_APP_ACCOUNT)
  @PutMapping(value = "/deactivate_default/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateAppAccountUnsetDefault(
      @PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder()
        .result(appAccountService.updateAppAccountDefault(id, false))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete app account")
  @Audit(type = EventType.DELETE_APP_ACCOUNT)
  @DeleteMapping(value = "/delete/{id}")
  public ApiRestResult<Boolean> deleteAppAccount(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder().result(appAccountService.deleteAppAccount(id)).build();
  }

  private final AppAccountService appAccountService;
}
