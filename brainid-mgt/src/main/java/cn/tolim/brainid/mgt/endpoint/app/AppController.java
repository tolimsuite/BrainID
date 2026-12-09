package cn.tolim.brainid.mgt.endpoint.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.query.app.AppQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppCreateResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppGetResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppCreateParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppSaveConfigParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppUpdateParam;
import cn.tolim.brainid.mgt.service.app.AppService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "App management")
@RestController
@AllArgsConstructor
@RequestMapping(value = APP_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class AppController {

  @Operation(summary = "Get app list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<AppListResult>> getAppList(PageModel page, AppQuery query) {
    Page<AppListResult> list = appService.getAppList(page, query);
    return ApiRestResult.<Page<AppListResult>>builder().result(list).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Create app")
  @Audit(type = EventType.ADD_APP)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<AppCreateResult> createApp(@RequestBody @Validated AppCreateParam param) {
    return ApiRestResult.<AppCreateResult>builder().result(appService.createApp(param)).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Update app")
  @Audit(type = EventType.UPDATE_APP)
  @PutMapping(value = "/update")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateApp(@RequestBody @Validated AppUpdateParam param) {
    return ApiRestResult.<Boolean>builder().result(appService.updateApp(param)).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Save app configuration")
  @Audit(type = EventType.UPDATE_APP)
  @PutMapping(value = "/save/config")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveAppConfig(@RequestBody @Valid AppSaveConfigParam param) {
    return ApiRestResult.<Boolean>builder().result(appService.saveAppConfig(param)).build();
  }

  @Operation(summary = "Get app configuration")
  @GetMapping(value = "/get/config/{appId}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Object> getAppConfig(@PathVariable String appId) {
    Object config = appService.getAppConfig(appId);
    return ApiRestResult.builder().result(config).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete app")
  @Audit(type = EventType.DELETE_APP)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteApp(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder().result(appService.deleteApp(id)).build();
  }

  @Operation(summary = "Get app details")
  @GetMapping(value = "/get/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<AppGetResult> getApp(@PathVariable(value = "id") String id) {
    AppGetResult result = appService.getApp(id);
    return ApiRestResult.<AppGetResult>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Enable app")
  @Audit(type = EventType.ENABLE_APP)
  @PutMapping(value = "/enable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> enableIdentitySource(@PathVariable(value = "id") String id) {
    boolean result = appService.enableApp(id);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Disable app")
  @Audit(type = EventType.DISABLE_APP)
  @PutMapping(value = "/disable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableIdentitySource(@PathVariable(value = "id") String id) {
    boolean result = appService.disableApp(id);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  private final AppService appService;
}
