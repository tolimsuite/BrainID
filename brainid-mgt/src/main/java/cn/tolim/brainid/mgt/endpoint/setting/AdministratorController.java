package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.enums.CheckValidityType;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.mgt.pojo.query.setting.AdministratorListQuery;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorResult;
import cn.tolim.brainid.mgt.pojo.save.setting.AdministratorCreateParam;
import cn.tolim.brainid.mgt.pojo.update.setting.AdministratorUpdateParam;
import cn.tolim.brainid.mgt.service.setting.AdministratorService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "System administrator")
@RestController
@AllArgsConstructor
@RequestMapping(
    value = SETTING_PATH + "/administrator",
    produces = MediaType.APPLICATION_JSON_VALUE)
public class AdministratorController {

  @Operation(summary = "Get administrator list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<AdministratorListResult>> getAdministratorList(
      PageModel model, AdministratorListQuery query) {
    Page<AdministratorListResult> result = administratorService.getAdministratorList(model, query);
    return ApiRestResult.<Page<AdministratorListResult>>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Create Administrator")
  @Audit(type = EventType.ADD_ADMINISTRATOR)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> createAdministrator(
      @RequestBody @Validated AdministratorCreateParam param) {
    Boolean result = administratorService.createAdministrator(param);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Update Administrator")
  @Audit(type = EventType.UPDATE_ADMINISTRATOR)
  @PutMapping(value = "/update")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateAdministrator(
      @RequestBody @Validated AdministratorUpdateParam param) {
    Boolean result = administratorService.updateAdministrator(param);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete Administrator")
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  @Audit(type = EventType.DELETE_ADMINISTRATOR)
  public ApiRestResult<Boolean> deleteAdministrator(@PathVariable(value = "id") String id) {
    Boolean result = administratorService.deleteAdministrator(id);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Enable Administrator")
  @Audit(type = EventType.ENABLE_ADMINISTRATOR)
  @PutMapping(value = "/enable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> enableAdministrator(@PathVariable(value = "id") String id) {
    Boolean result = administratorService.updateAdministratorStatus(id, UserStatus.ENABLED);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Disable Administrator")
  @Audit(type = EventType.DISABLE_ADMINISTRATOR)
  @PutMapping(value = "/disable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableAdministrator(@PathVariable(value = "id") String id) {
    Boolean result = administratorService.updateAdministratorStatus(id, UserStatus.DISABLED);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Validated
  @Operation(summary = "Reset administrator password")
  @Audit(type = EventType.RESET_ADMINISTRATOR_PASSWORD)
  @PutMapping(value = "/reset_password")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> resetAdministratorPassword(
      @NotEmpty(message = "ID must not be empty") @Parameter(description = "ID") String id,
      @NotEmpty(message = "Password must not be empty") @Parameter(description = "Password")
          String password) {
    Boolean result = administratorService.resetAdministratorPassword(id, password);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Operation(summary = "Get administrator details")
  @GetMapping(value = "/get/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<AdministratorResult> getAdministrator(
      @PathVariable(value = "id") String id) {
    AdministratorResult result = administratorService.getAdministrator(id);

    return ApiRestResult.<AdministratorResult>builder().result(result).build();
  }

  @Operation(summary = "Parameter validation")
  @GetMapping(value = "/param_check")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> administratorParamCheck(
      @Parameter(description = "Validation type")
          @NotNull(message = "Validation type must not be empty")
          CheckValidityType type,
      @Parameter(description = "Value") @NotEmpty(message = "Verification value must not be empty")
          String value,
      @Parameter(description = "ID") String id) {
    Boolean result = administratorService.administratorParamCheck(type, value, id);

    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  private final AdministratorService administratorService;
}
