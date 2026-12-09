package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateResult;
import cn.tolim.brainid.mgt.pojo.save.setting.EmailCustomTemplateSaveParam;
import cn.tolim.brainid.mgt.service.setting.MailTemplateService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Objects;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "Email template")
@RestController
@AllArgsConstructor
@RequestMapping(
    value = SETTING_PATH + "/mail_template",
    produces = MediaType.APPLICATION_JSON_VALUE)
public class MailTemplateController {

  @Validated
  @GetMapping(value = "/list")
  @Operation(summary = "Get email template list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<EmailTemplateListResult>> getEmailTemplateList() {
    List<EmailTemplateListResult> list = templateService.getEmailTemplateList();
    return ApiRestResult.<List<EmailTemplateListResult>>builder().result(list).build();
  }

  @Operation(summary = "Get email template details")
  @GetMapping(value = "/{type}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<EmailTemplateResult> getEmailTemplate(
      @PathVariable(value = "type") String type) {
    MailType templateType = MailType.getType(type);
    EmailTemplateResult result = templateService.getEmailTemplate(templateType);
    return ApiRestResult.<EmailTemplateResult>builder().result(result).build();
  }

  @Lock
  @Preview
  @PutMapping(value = "/save_custom/{type}")
  @Audit(type = EventType.SAVE_MAIL_TEMPLATE)
  @Operation(summary = "Save Email template")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveCustomEmailTemplate(
      @PathVariable(value = "type") String type,
      @RequestBody @Validated EmailCustomTemplateSaveParam param) {
    MailType templateType = MailType.getType(type);
    return ApiRestResult.<Boolean>builder()
        .result(!Objects.isNull(templateService.saveCustomEmailTemplate(templateType, param)))
        .build();
  }

  @Lock
  @Preview
  @PutMapping(value = "/disable_custom/{type}")
  @Operation(summary = "Disable custom email template")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableCustomEmailTemplate(
      @PathVariable(value = "type") String type) {
    templateService.disableCustomEmailTemplate(MailType.getType(type));
    return ApiRestResult.ok();
  }

  private final MailTemplateService templateService;
}
