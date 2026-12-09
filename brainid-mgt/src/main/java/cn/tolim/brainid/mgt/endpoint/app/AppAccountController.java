package cn.tolim.brainid.mgt.endpoint.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.query.app.AppAccountQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppAccountListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccountCreateParam;
import cn.tolim.brainid.mgt.service.app.AppAccountService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

  @Operation(summary = "Get app account list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<AppAccountListResult>> getAppAccountList(
      PageModel page, @Validated AppAccountQuery query) {
    return ApiRestResult.<Page<AppAccountListResult>>builder()
        .result(appAccountService.getAppAccountList(page, query))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Create App account")
  @Audit(type = EventType.ADD_APP_ACCOUNT)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> createAppAccount(
      @RequestBody @Validated AppAccountCreateParam param) {
    return ApiRestResult.<Boolean>builder()
        .result(appAccountService.createAppAccount(param))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete App account")
  @Audit(type = EventType.DELETE_APP_ACCOUNT)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteAppAccount(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder().result(appAccountService.deleteAppAccount(id)).build();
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

  private final AppAccountService appAccountService;
}
