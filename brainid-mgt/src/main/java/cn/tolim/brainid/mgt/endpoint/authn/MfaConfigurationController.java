package cn.tolim.brainid.mgt.endpoint.authn;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.constant.AuthnConstants;
import cn.tolim.brainid.core.security.mfa.MfaConfigurationService;
import cn.tolim.brainid.mgt.pojo.result.authn.MfaConfigurationResult;
import cn.tolim.brainid.mgt.pojo.save.authn.MfaConfigurationSaveParam;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "MFA configuration")
@RestController
@AllArgsConstructor
@RequestMapping(
    value = AuthnConstants.AUTHN_PATH + "/mfa",
    produces = MediaType.APPLICATION_JSON_VALUE)
public class MfaConfigurationController {

  @Operation(summary = "Get MFA configuration")
  @GetMapping("/config")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<MfaConfigurationResult> getMfaConfiguration() {
    MfaConfigurationResult result = new MfaConfigurationResult();
    result.setEnabledMethods(
        mfaConfigurationService.getEnabledMethods().stream().sorted().toList());
    result.setSupportedMethods(MfaConfigurationService.SUPPORTED_METHODS);
    return ApiRestResult.<MfaConfigurationResult>builder().result(result).build();
  }

  @Lock
  @Operation(summary = "Save MFA configuration")
  @Audit(type = EventType.SAVE_MFA_CONFIGURATION)
  @PutMapping("/config")
  @PreAuthorize(
      "authenticated and"
          + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveMfaConfiguration(
      @RequestBody @Validated MfaConfigurationSaveParam param) {
    mfaConfigurationService.saveEnabledMethods(param.getEnabledMethods());
    return ApiRestResult.<Boolean>builder().result(Boolean.TRUE).build();
  }

  private final MfaConfigurationService mfaConfigurationService;
}
