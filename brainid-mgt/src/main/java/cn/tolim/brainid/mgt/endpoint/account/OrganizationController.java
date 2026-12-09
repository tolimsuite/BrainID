package cn.tolim.brainid.mgt.endpoint.account;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.constant.AccountConstants;
import cn.tolim.brainid.mgt.pojo.result.account.*;
import cn.tolim.brainid.mgt.pojo.save.account.OrganizationCreateParam;
import cn.tolim.brainid.mgt.pojo.update.account.OrganizationUpdateParam;
import cn.tolim.brainid.mgt.service.account.OrganizationService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "Organization")
@RestController
@RequestMapping(
    value = AccountConstants.ORGANIZATION_PATH,
    produces = MediaType.APPLICATION_JSON_VALUE)
public class OrganizationController {

  @Lock
  @Preview
  @PostMapping(value = "/create")
  @Audit(type = EventType.CREATE_ORG)
  @Operation(summary = "Create organization")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> createOrganization(
      @RequestBody @Validated OrganizationCreateParam param) {
    return ApiRestResult.<Boolean>builder().result(organizationService.createOrg(param)).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Update organization")
  @Audit(type = EventType.UPDATE_ORG)
  @PutMapping(value = "/update")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateOrganization(
      @RequestBody @Validated OrganizationUpdateParam param) {
    return ApiRestResult.<Boolean>builder().result(organizationService.updateOrg(param)).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete organization")
  @Audit(type = EventType.DELETE_ORG)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteOrganization(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder().result(organizationService.deleteOrg(id)).build();
  }

  @Lock
  @Preview
  @Operation(summary = "Enable organization")
  @PutMapping(value = "/enable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> enableOrganization(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder()
        .result(organizationService.updateStatus(id, Boolean.TRUE))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Disable organization")
  @PutMapping(value = "/disable/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableOrganization(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder()
        .result(organizationService.updateStatus(id, Boolean.FALSE))
        .build();
  }

  @Lock
  @Preview
  @Operation(summary = "Move organization")
  @Audit(type = EventType.MOVE_ORGANIZATION)
  @PutMapping(value = "/move")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> moveOrganization(
      @RequestParam(value = "id") String id, @RequestParam(value = "parentId") String parentId) {
    return ApiRestResult.<Boolean>builder()
        .result(organizationService.moveOrganization(id, parentId))
        .build();
  }

  @GetMapping(value = "/get_root")
  @Operation(summary = "Get root organization")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<OrganizationRootResult> getRootOrganization() {
    OrganizationRootResult result = organizationService.getRootOrganization();
    return ApiRestResult.<OrganizationRootResult>builder().result(result).build();
  }

  @GetMapping(value = "/get_child")
  @Operation(summary = "Get child organizations")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<OrganizationChildResult>> getChildOrganization(
      @RequestParam(value = "parentId") String parentId) {
    List<OrganizationChildResult> list = organizationService.getChildOrganization(parentId);
    return ApiRestResult.<List<OrganizationChildResult>>builder().result(list).build();
  }

  @GetMapping(value = "/search")
  @Operation(summary = "Search organizations")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<SearchOrganizationResult>> searchOrganization(
      @RequestParam(value = "keyWord") String keyWord) {
    List<SearchOrganizationResult> list = organizationService.searchOrganization(keyWord);
    return ApiRestResult.<List<SearchOrganizationResult>>builder().result(list).build();
  }

  @GetMapping(value = "/search/tree")
  @Operation(summary = "Search organization tree")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<SearchOrganizationTreeResult>> filterOrganizationTree(
      @RequestParam(value = "keyWord") String keyWord) {
    List<SearchOrganizationTreeResult> list = organizationService.searchOrganizationTree(keyWord);
    return ApiRestResult.<List<SearchOrganizationTreeResult>>builder().result(list).build();
  }

  @Operation(summary = "Get organization details")
  @GetMapping(value = "/get/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<OrganizationResult> getOrganization(@PathVariable(value = "id") String id) {
    OrganizationResult result = organizationService.getOrganization(id);
    return ApiRestResult.<OrganizationResult>builder().result(result).build();
  }

  @Validated
  @Operation(summary = "Batch get organization details")
  @GetMapping(value = "/batch_get")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<BatchOrganizationResult>> batchGetOrganization(
      @RequestParam(value = "ids", required = false)
          @NotNull(message = "Organization ID must not be empty")
          List<String> ids) {
    List<BatchOrganizationResult> result = organizationService.batchGetOrganization(ids);
    return ApiRestResult.<List<BatchOrganizationResult>>builder().result(result).build();
  }

  private final OrganizationService organizationService;

  public OrganizationController(OrganizationService organizationService) {
    this.organizationService = organizationService;
  }
}
