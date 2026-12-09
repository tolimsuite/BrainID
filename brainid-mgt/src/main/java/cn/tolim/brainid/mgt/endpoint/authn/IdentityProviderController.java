package cn.tolim.brainid.mgt.endpoint.authn;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.constant.AuthnConstants;
import cn.tolim.brainid.mgt.pojo.query.authn.IdentityProviderListQuery;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderCreateResult;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderListResult;
import cn.tolim.brainid.mgt.pojo.result.authn.IdentityProviderResult;
import cn.tolim.brainid.mgt.pojo.save.authn.IdentityProviderCreateParam;
import cn.tolim.brainid.mgt.pojo.update.authn.IdpUpdateParam;
import cn.tolim.brainid.mgt.service.authn.IdentityProviderService;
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

@Tag(name = "Identity provider")
@Validated
@RestController
@RequestMapping(
    value = AuthnConstants.AUTHN_PATH + "/idp",
    produces = MediaType.APPLICATION_JSON_VALUE)
@AllArgsConstructor
public class IdentityProviderController {

  @Operation(summary = "Provider list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<IdentityProviderListResult>> getIdentityProviderList(
      PageModel pageModel, IdentityProviderListQuery query) {
    Page<IdentityProviderListResult> results =
        identityProviderService.getIdentityProviderList(pageModel, query);
    return ApiRestResult.<Page<IdentityProviderListResult>>builder().result(results).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Create Provider")
  @Audit(type = EventType.ADD_IDP)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<IdentityProviderCreateResult> createIdentityProvider(
      @RequestBody @Validated IdentityProviderCreateParam param) {
    IdentityProviderCreateResult result = identityProviderService.createIdp(param);
    return ApiRestResult.<IdentityProviderCreateResult>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Update Provider")
  @Audit(type = EventType.UPDATE_IDP)
  @PutMapping(value = "/update")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateIdentityProvider(
      @RequestBody @Validated IdpUpdateParam param) {
    boolean success = identityProviderService.updateIdentityProvider(param);
    return ApiRestResult.<Boolean>builder().result(success).build();
  }

  @Operation(summary = "Get provider details")
  @GetMapping(value = "/get/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<IdentityProviderResult> getIdentityProvider(
      @PathVariable(value = "id") String id) {
    IdentityProviderResult result = identityProviderService.getIdentityProvider(id);
    return ApiRestResult.<IdentityProviderResult>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Enable Provider")
  @Audit(type = EventType.ENABLE_IDP)
  @PutMapping(value = "/enable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> enableIdentityProvider(@PathVariable(value = "id") String id) {
    boolean result = identityProviderService.updateIdentityProviderStatus(id, true);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Disable Provider")
  @Audit(type = EventType.DISABLE_IDP)
  @PutMapping(value = "/disable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableIdentityProvider(@PathVariable(value = "id") String id) {
    boolean result = identityProviderService.updateIdentityProviderStatus(id, false);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete Provider")
  @Audit(type = EventType.DELETE_IDP)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteIdentityProvider(@PathVariable(value = "id") String id) {
    boolean result = identityProviderService.deleteIdentityProvider(id);
    return ApiRestResult.<Boolean>builder().result(result).build();
  }

  private final IdentityProviderService identityProviderService;
}
