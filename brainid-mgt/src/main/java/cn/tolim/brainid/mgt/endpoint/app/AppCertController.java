package cn.tolim.brainid.mgt.endpoint.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_PATH;

import cn.tolim.brainid.mgt.pojo.query.app.AppCertQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppCertListResult;
import cn.tolim.brainid.mgt.service.app.AppCertService;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "App certificate")
@RestController
@AllArgsConstructor
@RequestMapping(value = APP_PATH + "/cert", produces = MediaType.APPLICATION_JSON_VALUE)
public class AppCertController {

  @Operation(summary = "Get app certificate list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<AppCertListResult>> getAppCertListResult(
      @Validated AppCertQuery query) {
    List<AppCertListResult> list = appCertService.getAppCertListResult(query);
    return ApiRestResult.<List<AppCertListResult>>builder().result(list).build();
  }

  private final AppCertService appCertService;
}
