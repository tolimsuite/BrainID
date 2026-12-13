package cn.tolim.brainid.portal.endpoint;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_PATH;

import cn.tolim.brainid.portal.pojo.query.GetAppGroupListQuery;
import cn.tolim.brainid.portal.pojo.query.GetAppListQuery;
import cn.tolim.brainid.portal.pojo.result.AppGroupListResult;
import cn.tolim.brainid.portal.pojo.result.GetAppListResult;
import cn.tolim.brainid.portal.service.AppService;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

@Tag(name = "App management")
@RestController
@RequestMapping(value = APP_PATH)
@AllArgsConstructor
public class AppController {

  @Operation(summary = "Get app count")
  @GetMapping(value = "/count")
  public ApiRestResult<String> getAppCount(String groupId) {
    Long count;
    if (StringUtils.isEmpty(groupId)) {
      count = appService.getAppCount();
    } else {
      count = appService.getAppCount(groupId);
    }
    return ApiRestResult.ok(count.toString());
  }

  @Operation(summary = "Get app list")
  @GetMapping(value = "/list")
  public ApiRestResult<Page<GetAppListResult>> getAppList(
      GetAppListQuery query, @Valid PageModel pageModel) {
    Page<GetAppListResult> list = appService.getAppList(query, pageModel);
    return ApiRestResult.ok(list);
  }

  @Operation(summary = "Get grouped app list")
  @GetMapping(value = "/group_list")
  public ApiRestResult<List<AppGroupListResult>> getAppGroupList(
      GetAppGroupListQuery appGroupQuery) {
    List<AppGroupListResult> list = appService.getAppGroupList(appGroupQuery);
    return ApiRestResult.ok(list);
  }

  private final AppService appService;
}
