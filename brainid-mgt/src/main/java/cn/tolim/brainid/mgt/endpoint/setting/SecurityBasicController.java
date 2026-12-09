package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SECURITY_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.result.setting.SecurityBasicConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SecurityBasicSaveParam;
import cn.tolim.brainid.mgt.service.setting.SecuritySettingService;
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
@Tag(name = "Security basic settings")
@RestController
@RequestMapping(value = SECURITY_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
@AllArgsConstructor
public class SecurityBasicController {

  @Operation(summary = "Get basic configuration")
  @GetMapping(value = "/basic/config")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<SecurityBasicConfigResult> getBasicConfig() {
    SecurityBasicConfigResult result = securitySettingService.getBasicConfig();
    return ApiRestResult.<SecurityBasicConfigResult>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Save basic configuration")
  @Audit(type = EventType.SAVE_LOGIN_SECURITY_BASIC_SETTINGS)
  @PostMapping(value = "/basic/save")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> save(@Validated @RequestBody SecurityBasicSaveParam param) {
    return ApiRestResult.<Boolean>builder()
        .result(securitySettingService.saveBasicConfig(param))
        .build();
  }

  private final SecuritySettingService securitySettingService;
}
