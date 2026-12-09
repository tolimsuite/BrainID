package cn.tolim.brainid.mgt.endpoint.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.query.app.AppAccessPolicyQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppAccessPolicyResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccessPolicyCreateParam;
import cn.tolim.brainid.mgt.service.app.AppAccessPolicyService;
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
@Tag(name = "App access policy")
@RestController
@AllArgsConstructor
@RequestMapping(value = APP_PATH + "/access_policy", produces = MediaType.APPLICATION_JSON_VALUE)
public class AppAccessPolicyController {

  @Operation(summary = "Get app access policy list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<AppAccessPolicyResult>> getAppAccessPolicyList(
      PageModel page, @Validated AppAccessPolicyQuery query) {
    return ApiRestResult.<Page<AppAccessPolicyResult>>builder()
        .result(appAccessPolicyService.getAppAccessPolicyList(page, query))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Create app access policy")
  @Audit(type = EventType.APP_AUTHORIZATION)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> createAppAccessPolicy(
      @RequestBody @Validated AppAccessPolicyCreateParam param) {
    return ApiRestResult.<Boolean>builder()
        .result(appAccessPolicyService.createAppAccessPolicy(param))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Cancel app access policy")
  @Audit(type = EventType.APP_CANCEL_ACCESS_POLICY)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteAppAccessPolicy(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder()
        .result(appAccessPolicyService.deleteAppAccessPolicy(id))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Enable app access policy")
  @Audit(type = EventType.ENABLE_APP_ACCESS_POLICY)
  @PutMapping(value = "/enable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> enableAppAccessPolicy(@PathVariable(value = "id") String id) {
    Boolean result = appAccessPolicyService.enableAppAccessPolicy(id);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Disable app access policy")
  @Audit(type = EventType.DISABLE_APP_ACCESS_POLICY)
  @PutMapping(value = "/disable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableAppAccessPolicy(@PathVariable(value = "id") String id) {
    Boolean result = appAccessPolicyService.disableAppAccessPolicy(id);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  private final AppAccessPolicyService appAccessPolicyService;
}
