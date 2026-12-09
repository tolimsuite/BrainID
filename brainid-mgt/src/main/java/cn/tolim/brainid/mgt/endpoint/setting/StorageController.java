package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.result.setting.StorageProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.StorageConfigSaveParam;
import cn.tolim.brainid.mgt.service.setting.StorageSettingService;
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
@Tag(name = "Storage configuration")
@RestController
@RequestMapping(value = SETTING_PATH + "/storage", produces = MediaType.APPLICATION_JSON_VALUE)
@AllArgsConstructor
public class StorageController {

  @Lock
  @Preview
  @Validated
  @Operation(summary = "Disable storage service")
  @Audit(type = EventType.OFF_STORAGE_SERVICE)
  @PutMapping(value = "/disable")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableStorage() {
    Boolean result = storageSettingsService.disableStorage();
    return ApiRestResult.ok(result);
  }

  @Lock
  @Preview
  @Validated
  @Operation(summary = "Save storage configuration")
  @Audit(type = EventType.SAVE_STORAGE_SERVICE)
  @PostMapping(value = "/save")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveStorageConfig(@RequestBody StorageConfigSaveParam param) {
    Boolean result = storageSettingsService.saveStorageConfig(param);
    return ApiRestResult.ok(result);
  }

  @Operation(summary = "Get storage configuration")
  @GetMapping(value = "/config")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<StorageProviderConfigResult> getStorageConfig() {
    StorageProviderConfigResult result = storageSettingsService.getStorageConfig();
    return ApiRestResult.ok(result);
  }

  private final StorageSettingService storageSettingsService;
}
