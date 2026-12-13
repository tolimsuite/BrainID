package cn.tolim.brainid.mgt.endpoint.identitysource;

import static cn.tolim.brainid.communal.constant.AccountConstants.IDENTITY_SOURCE_PATH;

import cn.tolim.brainid.mgt.pojo.query.identity.IdentitySourceEventRecordListQuery;
import cn.tolim.brainid.mgt.pojo.result.identitysource.IdentitySourceEventRecordListResult;
import cn.tolim.brainid.mgt.service.identitysource.IdentitySourceEventRecordService;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

@Validated
@Tag(name = "Identity source event")
@RestController
@AllArgsConstructor
@RequestMapping(
    value = IDENTITY_SOURCE_PATH + "/event",
    produces = MediaType.APPLICATION_JSON_VALUE)
public class IdentitySourceEventController {

  @Operation(summary = "Identity source event list")
  @GetMapping(value = "/record_list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<IdentitySourceEventRecordListResult>>
      getIdentitySourceSynchronizeRecordList(
          @Valid PageModel pageModel, IdentitySourceEventRecordListQuery query) {
    Page<IdentitySourceEventRecordListResult> results =
        identitySourceEventRecordService.getIdentitySourceEventRecordList(query, pageModel);
    return ApiRestResult.<Page<IdentitySourceEventRecordListResult>>builder()
        .result(results)
        .build();
  }

  private final IdentitySourceEventRecordService identitySourceEventRecordService;
}
