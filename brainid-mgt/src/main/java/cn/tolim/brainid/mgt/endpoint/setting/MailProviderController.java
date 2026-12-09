package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.core.message.MsgVariable;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.MailProviderSaveParam;
import cn.tolim.brainid.mgt.service.setting.MessageSettingService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.HashMap;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "Mail provider")
@RestController
@AllArgsConstructor
@RequestMapping(value = SETTING_PATH + "/message/mail_provider")
public class MailProviderController {

  @Lock
  @Preview
  @Validated
  @Operation(summary = "Save mail provider configuration")
  @Audit(type = EventType.SAVE_MAIL_SERVICE)
  @PostMapping("save")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveEmailProviderConfig(@RequestBody MailProviderSaveParam param) {
    Boolean result = messageSettingService.saveMailProviderConfig(param);
    return ApiRestResult.ok(result);
  }

  @Operation(summary = "Get mail provider configuration")
  @GetMapping("config")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<EmailProviderConfigResult> getEmailProviderConfig() {
    return ApiRestResult.ok(messageSettingService.getMailProviderConfig());
  }

  @Lock
  @Preview
  @Validated
  @Operation(summary = "Disable mail provider")
  @Audit(type = EventType.OFF_MAIL_SERVICE)
  @PutMapping(value = "/disable")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableMailProvider() {
    Boolean result = messageSettingService.disableMailProvider();
    return ApiRestResult.ok(result);
  }

  @Lock
  @Preview
  @Operation(summary = "Send test email")
  @GetMapping(value = "/test")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> sendMail(MailType mailType, String receiver) {
    HashMap<String, Object> map = new HashMap<>(16);
    if (mailType == MailType.UPDATE_PASSWORD
        || mailType == MailType.UPDATE_BIND_MAIL
        || mailType == MailType.RESET_PASSWORD) {
      map.put(MsgVariable.VERIFY_CODE, RandomStringUtils.randomAlphanumeric(6));
    }
    map.put(MsgVariable.TEST, "(TEST)");
    map.put(MsgVariable.EXPIRE_DAYS, "3");
    map.put("verify_link", ContextService.getPortalPublicBaseUrl());
    mailMsgEventPublish.publish(mailType, receiver, map);
    return ApiRestResult.ok();
  }

  private final MailMsgEventPublish mailMsgEventPublish;

  private final MessageSettingService messageSettingService;
}
