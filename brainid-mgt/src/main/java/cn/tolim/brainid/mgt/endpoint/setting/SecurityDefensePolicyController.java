package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.result.setting.SecurityDefensePolicyConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityDefensePolicyParam;
import cn.tolim.brainid.mgt.service.setting.SecurityDefensePolicyService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "Security defense policy")
@RestController
@AllArgsConstructor
@RequestMapping(
    value = SETTING_PATH + "/security/defense_policy",
    produces = MediaType.APPLICATION_JSON_VALUE)
public class SecurityDefensePolicyController {

  @Lock
  @Preview
  @Operation(summary = "Save security defense policy")
  @Audit(type = EventType.SAVE_SECURITY_POLICY_SETTINGS)
  @PostMapping(value = "/save")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveSecurityDefenseStrategyConfig(
      @RequestBody @Validated SecurityDefensePolicyParam param) {
    Boolean result = securityDefenseStrategyService.saveSecurityDefensePolicyConfig(param);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Operation(summary = "Get security policy")
  @GetMapping(value = "/config")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<SecurityDefensePolicyConfigResult> getSecurityPolicyConfig() {
    SecurityDefensePolicyConfigResult result =
        securityDefenseStrategyService.getSecurityPolicyConfig();

    return ApiRestResult.<SecurityDefensePolicyConfigResult>builder().result(result).build();
  }

  private final SecurityDefensePolicyService securityDefenseStrategyService;
}
