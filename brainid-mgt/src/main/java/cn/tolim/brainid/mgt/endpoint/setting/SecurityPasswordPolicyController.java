package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SECURITY_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.result.setting.PasswordPolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.result.setting.WeakPasswordLibListResult;
import cn.tolim.brainid.mgt.pojo.save.setting.PasswordPolicySaveParam;
import cn.tolim.brainid.mgt.service.setting.PasswordPolicyService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "Password policy configuration")
@RestController
@RequiredArgsConstructor
@RequestMapping(
    value = SECURITY_PATH + "/password_policy",
    produces = MediaType.APPLICATION_JSON_VALUE)
public class SecurityPasswordPolicyController {

  @GetMapping(value = "/config")
  @Operation(summary = "Get password policy")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<PasswordPolicyConfigResult> config() {
    PasswordPolicyConfigResult result = passwordPolicyService.getPasswordPolicyConfig();
    return ApiRestResult.<PasswordPolicyConfigResult>builder().result(result).build();
  }

  @Lock
  @Preview
  @PostMapping(value = "/save")
  @Audit(type = EventType.SAVE_PASSWORD_POLICY)
  @Operation(summary = "Save password policy")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> save(@Validated @RequestBody PasswordPolicySaveParam param) {
    return ApiRestResult.<Boolean>builder()
        .result(passwordPolicyService.savePasswordPolicyConfig(param))
        .build();
  }

  @GetMapping(value = "/weak_password_lib")
  @Operation(summary = "Get system weak password library")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<WeakPasswordLibListResult>> getWeakPasswordLibList() {
    List<WeakPasswordLibListResult> result = passwordPolicyService.getWeakPasswordLibList();

    return ApiRestResult.<List<WeakPasswordLibListResult>>builder().result(result).build();
  }

  private final PasswordPolicyService passwordPolicyService;
}
