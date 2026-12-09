package cn.tolim.brainid.openapi.endpoint;

import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.APP_ACCOUNT_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.openapi.common.OpenApiResponse;
import cn.tolim.brainid.openapi.pojo.query.OapiV1AppAccountQuery;
import cn.tolim.brainid.openapi.pojo.result.AppAccountListResult;
import cn.tolim.brainid.openapi.pojo.save.AppAccountCreateParam;
import cn.tolim.brainid.openapi.service.AppAccountService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "App account")
@RestController
@RequiredArgsConstructor
@RequestMapping(value = APP_ACCOUNT_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class AppAccountController {

  @Operation(summary = "Get app account list")
  @GetMapping(value = "/list")
  public OpenApiResponse<Page<AppAccountListResult>> getAppAccountList(
      PageModel page, @Validated OapiV1AppAccountQuery query) {
    return OpenApiResponse.success((appAccountService.getAppAccountList(page, query)));
  }

  @Lock
  @Preview
  @PostMapping(value = "/create")
  @Audit(type = EventType.ADD_APP_ACCOUNT)
  @Operation(summary = "Create app account")
  public OpenApiResponse<Void> createAppAccount(
      @RequestBody @Validated AppAccountCreateParam param) {
    appAccountService.createAppAccount(param);
    return OpenApiResponse.success();
  }

  @Lock
  @Preview
  @Operation(summary = "Delete app account")
  @Audit(type = EventType.DELETE_APP_ACCOUNT)
  @DeleteMapping(value = "/delete/{id}")
  public OpenApiResponse<Void> deleteAppAccount(@PathVariable(value = "id") String id) {
    appAccountService.deleteAppAccount(id);
    return OpenApiResponse.success();
  }

  private final AppAccountService appAccountService;
}
