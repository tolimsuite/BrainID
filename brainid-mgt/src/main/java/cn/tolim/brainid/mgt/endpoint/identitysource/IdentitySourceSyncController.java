package cn.tolim.brainid.mgt.endpoint.identitysource;

import static cn.tolim.brainid.communal.constant.AccountConstants.IDENTITY_SOURCE_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceSyncHistoryListQuery;
import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceSyncRecordListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceSyncHistoryListResult;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceSyncRecordListResult;
import cn.tolim.brainid.mgt.service.identitysource.IdentitySourceSyncService;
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
@Tag(name = "Identity source synchronization")
@RestController
@AllArgsConstructor
@RequestMapping(value = IDENTITY_SOURCE_PATH + "/sync", produces = MediaType.APPLICATION_JSON_VALUE)
public class IdentitySourceSyncController {

  @Lock
  @Preview
  @Operation(summary = "Execute Identity source synchronization")
  @Audit(type = EventType.IDENTITY_RESOURCE_SYNC)
  @PostMapping(value = "/execute/{id}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Void> executeIdentitySourceSync(@PathVariable String id) {
    identitySourceSyncService.executeIdentitySourceSync(id);
    return ApiRestResult.ok();
  }

  @Operation(summary = "Sync history list")
  @GetMapping(value = "/history_list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<IdentitySourceSyncHistoryListResult>> getIdentitySourceSyncHistoryList(
      PageModel pageModel, IdentitySourceSyncHistoryListQuery query) {
    Page<IdentitySourceSyncHistoryListResult> results =
        identitySourceSyncService.getIdentitySourceSyncHistoryList(query, pageModel);
    return ApiRestResult.<Page<IdentitySourceSyncHistoryListResult>>builder()
        .result(results)
        .build();
  }

  @Operation(summary = "Sync record list")
  @GetMapping(value = "/record_list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<IdentitySourceSyncRecordListResult>> getIdentitySourceSyncRecordList(
      PageModel pageModel, @Validated IdentitySourceSyncRecordListQuery query) {
    Page<IdentitySourceSyncRecordListResult> results =
        identitySourceSyncService.getIdentitySourceSyncRecordList(query, pageModel);
    return ApiRestResult.<Page<IdentitySourceSyncRecordListResult>>builder()
        .result(results)
        .build();
  }

  private final IdentitySourceSyncService identitySourceSyncService;
}
