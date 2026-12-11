package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_PATH;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.mgt.pojo.result.setting.SmsTemplateListResult;
import cn.tolim.brainid.mgt.service.setting.SmsTemplateService;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "SMS template")
@RestController
@AllArgsConstructor
@RequestMapping(value = SETTING_PATH + "/sms_template", produces = MediaType.APPLICATION_JSON_VALUE)
public class SmsTemplateController {

  @GetMapping(value = "/list")
  @Operation(summary = "Get SMS template list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<SmsTemplateListResult>> getSmsTemplateList(
      @NotNull(message = "{validation.mgt.language.required}") @Parameter(description = "Language")
          Language language) {
    List<SmsTemplateListResult> list = smsTemplateService.getSmsTemplateList(language);
    return ApiRestResult.<List<SmsTemplateListResult>>builder().result(list).build();
  }

  private final SmsTemplateService smsTemplateService;
}
