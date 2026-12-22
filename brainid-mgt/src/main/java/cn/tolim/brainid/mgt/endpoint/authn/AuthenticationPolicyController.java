package cn.tolim.brainid.mgt.endpoint.authn;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.constant.AuthnConstants;
import cn.tolim.brainid.mgt.pojo.query.authn.AuthenticationPolicyListQuery;
import cn.tolim.brainid.mgt.pojo.result.authn.AuthenticationPolicyResult;
import cn.tolim.brainid.mgt.pojo.result.authn.RegionOptionResult;
import cn.tolim.brainid.mgt.pojo.save.authn.AuthenticationPolicySaveParam;
import cn.tolim.brainid.mgt.service.authn.AuthenticationPolicyService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "Authentication policy")
@RestController
@AllArgsConstructor
@RequestMapping(
    value = AuthnConstants.AUTHN_PATH + "/authentication_policy",
    produces = MediaType.APPLICATION_JSON_VALUE)
public class AuthenticationPolicyController {

  @Operation(summary = "Authentication policy list")
  @GetMapping("/list")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<AuthenticationPolicyResult>> getPolicyList(
      @Valid PageModel pageModel, AuthenticationPolicyListQuery query) {
    return ApiRestResult.<Page<AuthenticationPolicyResult>>builder()
        .result(authenticationPolicyService.getPolicyList(pageModel, query))
        .build();
  }

  @Operation(summary = "Get authentication policy")
  @GetMapping("/get/{id}")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<AuthenticationPolicyResult> getPolicy(@PathVariable String id) {
    return ApiRestResult.<AuthenticationPolicyResult>builder()
        .result(authenticationPolicyService.getPolicy(id))
        .build();
  }

  @Operation(summary = "List selectable regions")
  @GetMapping("/regions")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<RegionOptionResult>> getRegions() {
    return ApiRestResult.<List<RegionOptionResult>>builder()
        .result(authenticationPolicyService.getRegions())
        .build();
  }

  @Lock
  @Operation(summary = "Create authentication policy")
  @Audit(type = EventType.CREATE_AUTHENTICATION_POLICY)
  @PostMapping("/create")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<String> createPolicy(
      @RequestBody @Valid AuthenticationPolicySaveParam param) {
    return ApiRestResult.<String>builder()
        .result(authenticationPolicyService.createPolicy(param))
        .build();
  }

  @Lock
  @Operation(summary = "Update authentication policy")
  @Audit(type = EventType.UPDATE_AUTHENTICATION_POLICY)
  @PutMapping("/update/{id}")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updatePolicy(
      @PathVariable String id, @RequestBody @Valid AuthenticationPolicySaveParam param) {
    return ApiRestResult.<Boolean>builder()
        .result(authenticationPolicyService.updatePolicy(id, param))
        .build();
  }

  @Lock
  @Operation(summary = "Delete authentication policy")
  @Audit(type = EventType.DELETE_AUTHENTICATION_POLICY)
  @DeleteMapping("/delete/{id}")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deletePolicy(@PathVariable String id) {
    return ApiRestResult.<Boolean>builder()
        .result(authenticationPolicyService.deletePolicy(id))
        .build();
  }

  @Lock
  @Operation(summary = "Enable authentication policy")
  @Audit(type = EventType.ENABLE_AUTHENTICATION_POLICY)
  @PutMapping("/enable/{id}")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> enablePolicy(@PathVariable String id) {
    return ApiRestResult.<Boolean>builder()
        .result(authenticationPolicyService.updatePolicyStatus(id, true))
        .build();
  }

  @Lock
  @Operation(summary = "Disable authentication policy")
  @Audit(type = EventType.DISABLE_AUTHENTICATION_POLICY)
  @PutMapping("/disable/{id}")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disablePolicy(@PathVariable String id) {
    return ApiRestResult.<Boolean>builder()
        .result(authenticationPolicyService.updatePolicyStatus(id, false))
        .build();
  }

  private final AuthenticationPolicyService authenticationPolicyService;
}
