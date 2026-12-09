package cn.tolim.brainid.mgt.endpoint.identitysource;

import static cn.tolim.brainid.communal.constant.AccountConstants.IDENTITY_SOURCE_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.identitysource.core.event.IdentitySourceEventUtils;
import cn.tolim.brainid.mgt.converter.identitysource.IdentitySourceConverter;
import cn.tolim.brainid.mgt.pojo.other.IdentitySourceConfigValidatorParam;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceConfigGetResult;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceGetResult;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceListResult;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceConfigSaveParam;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceCreateParam;
import cn.tolim.brainid.mgt.pojo.save.identitysource.IdentitySourceCreateResult;
import cn.tolim.brainid.mgt.pojo.update.identity.IdentitySourceUpdateParam;
import cn.tolim.brainid.mgt.service.identitysource.IdentitySourceService;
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
@Tag(name = "Identity source management")
@RestController
@AllArgsConstructor
@RequestMapping(value = IDENTITY_SOURCE_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class IdentitySourceController {

  @Operation(summary = "Identity source list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<IdentitySourceListResult>> getIdentitySourceList(
      PageModel pageModel, IdentitySourceListQuery query) {
    Page<IdentitySourceListResult> results =
        identitySourceService.getIdentitySourceList(query, pageModel);
    return ApiRestResult.<Page<IdentitySourceListResult>>builder().result(results).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Create identity source")
  @Audit(type = EventType.CREATE_IDENTITY_RESOURCE)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<IdentitySourceCreateResult> createIdentitySource(
      @RequestBody @Validated IdentitySourceCreateParam param) {
    IdentitySourceCreateResult result = identitySourceService.createIdentitySource(param);
    IdentitySourceEventUtils.register(result.getId());
    return ApiRestResult.<IdentitySourceCreateResult>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Update identity source")
  @Audit(type = EventType.UPDATE_IDENTITY_RESOURCE)
  @PutMapping(value = "/update")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateIdentitySource(
      @RequestBody @Validated IdentitySourceUpdateParam param) {
    boolean success = identitySourceService.updateIdentitySource(param);

    IdentitySourceEventUtils.register(param.getId());
    return ApiRestResult.<Boolean>builder().result(success).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Save Identity source configuration")
  @PutMapping(value = "/save/config")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveIdentitySourceConfig(
      @RequestBody @Validated IdentitySourceConfigSaveParam param) {
    boolean success = identitySourceService.saveIdentitySourceConfig(param);

    IdentitySourceEventUtils.register(param.getId());
    return ApiRestResult.<Boolean>builder().result(success).build();
  }

  @Lock
  @Operation(summary = "Get identity source configuration")
  @GetMapping(value = "/get/config/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<IdentitySourceConfigGetResult> getIdentitySourceConfig(
      @PathVariable(value = "id") String id) {
    IdentitySourceEntity entity = identitySourceService.getIdentitySource(id);
    IdentitySourceConfigGetResult result =
        identitySourceConverter.entityConverterToIdentitySourceConfigGetResult(entity);
    return ApiRestResult.<IdentitySourceConfigGetResult>builder().result(result).build();
  }

  @Operation(summary = "Get identity provider")
  @GetMapping(value = "/get/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<IdentitySourceGetResult> getIdentitySource(
      @PathVariable(value = "id") String id) {
    IdentitySourceEntity entity = identitySourceService.getIdentitySource(id);
    IdentitySourceGetResult result =
        identitySourceConverter.entityConverterToIdentitySourceGetResult(entity);
    return ApiRestResult.<IdentitySourceGetResult>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Enable identity source")
  @Audit(type = EventType.ENABLE_IDENTITY_RESOURCE)
  @PutMapping(value = "/enable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> enableIdentitySource(@PathVariable(value = "id") String id) {
    boolean result = identitySourceService.enableIdentitySource(id);

    IdentitySourceEventUtils.register(id);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Disable identity source")
  @Audit(type = EventType.DISABLE_IDENTITY_RESOURCE)
  @PutMapping(value = "/disable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableIdentitySource(@PathVariable(value = "id") String id) {
    boolean result = identitySourceService.disableIdentitySource(id);

    IdentitySourceEventUtils.destroy(id);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete identity source")
  @Audit(type = EventType.DELETE_IDENTITY_RESOURCE)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteIdentitySource(@PathVariable String id) {
    boolean success = identitySourceService.deleteIdentitySource(id);

    IdentitySourceEventUtils.destroy(id);
    return ApiRestResult.<Boolean>builder().result(success).build();
  }

  @Operation(summary = "Identity source configuration validation")
  @PostMapping(value = "/config_validator")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> identitySourceConfigValidator(
      @RequestBody @Validated IdentitySourceConfigValidatorParam param) {
    boolean success = identitySourceService.identitySourceConfigValidator(param);
    return ApiRestResult.<Boolean>builder().result(success).build();
  }

  private final IdentitySourceService identitySourceService;

  private final IdentitySourceConverter identitySourceConverter;
}
