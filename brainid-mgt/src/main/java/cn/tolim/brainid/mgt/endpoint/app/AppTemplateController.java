package cn.tolim.brainid.mgt.endpoint.app;

import static cn.tolim.brainid.communal.constant.AppConstants.APP_PATH;

import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.mgt.pojo.result.app.AppTemplateResult;
import cn.tolim.brainid.mgt.service.app.AppTemplateService;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "App template")
@RestController
@RequiredArgsConstructor
@RequestMapping(value = APP_PATH + "/template", produces = MediaType.APPLICATION_JSON_VALUE)
public class AppTemplateController {

  @Operation(summary = "Template list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<AppTemplateResult>> getAppTemplateList(
      @RequestParam(value = "name", required = false) String name) {
    return ApiRestResult.ok(templateService.getAppTemplateList(AppType.STANDARD, name));
  }

  @Operation(summary = "Template form schema")
  @GetMapping(value = "/form_schema")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Object> getAppTemplateFormSchema(
      @Validated
          @Parameter(description = "Template code")
          @NotEmpty(message = "{validation.mgt.template_code.required}")
          @RequestParam(value = "code", required = false)
          String code) {
    return ApiRestResult.ok(templateService.getAppTemplateFormSchema(code));
  }

  private final AppTemplateService templateService;
}
