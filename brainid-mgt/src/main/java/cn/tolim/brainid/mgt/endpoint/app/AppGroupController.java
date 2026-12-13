package cn.tolim.brainid.mgt.endpoint.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.query.app.AppGroupAssociationListQuery;
import cn.tolim.brainid.mgt.pojo.query.app.AppGroupListQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppGroupGetResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppGroupListResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppGroupCreateParam;
import cn.tolim.brainid.mgt.pojo.update.app.AppGroupUpdateParam;
import cn.tolim.brainid.mgt.service.app.AppGroupService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import com.google.common.collect.Lists;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "App group management")
@RestController
@AllArgsConstructor
@RequestMapping(value = APP_PATH + "/group", produces = MediaType.APPLICATION_JSON_VALUE)
public class AppGroupController {

  @Operation(summary = "Get group list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<AppGroupListResult>> getAppGroupList(
      @Valid PageModel page, AppGroupListQuery query) {
    Page<AppGroupListResult> list = appGroupService.getAppGroupList(page, query);
    return ApiRestResult.<Page<AppGroupListResult>>builder().result(list).build();
  }

  @Lock
  @Operation(summary = "Create App group")
  @Audit(type = EventType.ADD_APP_GROUP)
  @PostMapping(value = "/create")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> createAppGroup(@RequestBody @Validated AppGroupCreateParam param) {
    return ApiRestResult.<Boolean>builder().result(appGroupService.createAppGroup(param)).build();
  }

  @Lock
  @Operation(summary = "Update App group")
  @Audit(type = EventType.UPDATE_APP_GROUP)
  @PutMapping(value = "/update")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> updateAppGroup(@RequestBody @Validated AppGroupUpdateParam param) {
    return ApiRestResult.<Boolean>builder().result(appGroupService.updateAppGroup(param)).build();
  }

  @Lock
  @Operation(summary = "Delete App group")
  @Audit(type = EventType.DELETE_APP_GROUP)
  @DeleteMapping(value = "/delete/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> deleteAppGroup(@PathVariable(value = "id") String id) {
    return ApiRestResult.<Boolean>builder().result(appGroupService.deleteAppGroup(id)).build();
  }

  @Operation(summary = "Get app group details")
  @GetMapping(value = "/get/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<AppGroupGetResult> getAppGroup(@PathVariable(value = "id") String id) {
    AppGroupGetResult result = appGroupService.getAppGroup(id);
    return ApiRestResult.<AppGroupGetResult>builder().result(result).build();
  }

  @Lock
  @Operation(summary = "Remove app group association")
  @Audit(type = EventType.REMOVE_APP_GROUP_ASSOCIATION)
  @DeleteMapping(value = "/remove_association/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> removeAssociation(
      @PathVariable(value = "id") String id,
      @NotEmpty(message = "{validation.mgt.app_id.required}") @Parameter(description = "App ID list")
          String[] appIds) {
    return ApiRestResult.<Boolean>builder()
        .result(appGroupService.batchRemoveAssociation(id, Lists.newArrayList(appIds)))
        .build();
  }

  @Operation(summary = "Get apps in group")
  @GetMapping(value = "/{id}/app_list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<AppListResult>> getAppGroupAssociationList(
      @PathVariable(value = "id") String id,
      @Valid PageModel model,
      AppGroupAssociationListQuery query) {
    return ApiRestResult.<Page<AppListResult>>builder()
        .result(appGroupService.getAppGroupAssociationList(model, id, query))
        .build();
  }

  private final AppGroupService appGroupService;
}
