package cn.tolim.brainid.mgt.endpoint.setting;

import static cn.tolim.brainid.communal.constant.SettingConstants.SETTING_PATH;
import static cn.tolim.brainid.core.message.MsgVariable.EXPIRE_DAYS;
import static cn.tolim.brainid.core.message.sms.SmsMsgEventPublish.USERNAME;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.enums.MessageCategory;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.core.message.MsgVariable;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.mgt.pojo.result.setting.SmsProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.SmsProviderSaveParam;
import cn.tolim.brainid.mgt.service.setting.MessageSettingService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.preview.Preview;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.password.PasswordGenerator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import lombok.AllArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "SMS provider")
@RestController
@AllArgsConstructor
@RequestMapping(value = SETTING_PATH + "/message/sms_provider")
public class SmsProviderController {

  @Lock
  @Preview
  @Validated
  @Operation(summary = "Disable SMS provider")
  @Audit(type = EventType.OFF_SMS_SERVICE)
  @PutMapping(value = "/disable")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> disableSmsProvider() {
    Boolean result = messageSettingService.disableSmsProvider();
    return ApiRestResult.ok(result);
  }

  @Lock
  @Preview
  @Validated
  @Operation(summary = "Save SMS provider configuration")
  @Audit(type = EventType.SAVE_SMS_SERVICE)
  @PostMapping("save")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> saveSmsProviderConfig(@RequestBody SmsProviderSaveParam param) {
    Boolean result = messageSettingService.saveSmsProviderConfig(param);
    return ApiRestResult.ok(result);
  }

  @Operation(summary = "Get SMS provider configuration")
  @GetMapping("/config")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<SmsProviderConfigResult> getSmsProviderConfig() {
    SmsProviderConfigResult result = messageSettingService.getSmsProviderConfig();
    return ApiRestResult.ok(result);
  }

  @Lock
  @Preview
  @Operation(summary = "Send test SMS")
  @GetMapping(value = "/test")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Boolean> sendSms(SmsType smsType, String receiver) {
    if (MessageCategory.NOTICE.equals(smsType.getCategory())) {
      LinkedHashMap<String, String> parameter = new LinkedHashMap<>(16);
      boolean flag =
          SmsType.WELCOME_SMS == smsType
              || SmsType.RESET_PASSWORD == smsType
              || SmsType.RESET_PASSWORD_SUCCESS == smsType;
      if (flag) {
        parameter.put(USERNAME, "test");
      }
      if (flag) {
        parameter.put(MsgVariable.PASSWORD, passwordGenerator.generatePassword());
      }
      if (SmsType.PASSWORD_SOON_EXPIRED_REMIND == smsType) {
        parameter.put(EXPIRE_DAYS, "3");
      }
      smsMsgEventPublish.publish(smsType, receiver, parameter);
    } else {
      smsMsgEventPublish.publishVerifyCode(receiver, smsType, "123456");
    }
    return ApiRestResult.ok();
  }

  private final MessageSettingService messageSettingService;

  private final SmsMsgEventPublish smsMsgEventPublish;

  private final PasswordGenerator passwordGenerator;
}
