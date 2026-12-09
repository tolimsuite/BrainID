package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.mgt.pojo.result.setting.EmailProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.result.setting.SmsProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.MailProviderSaveParam;
import cn.tolim.brainid.mgt.pojo.save.setting.SmsProviderSaveParam;

public interface MessageSettingService extends SettingService {

  Boolean saveMailProviderConfig(MailProviderSaveParam param);

  Boolean saveSmsProviderConfig(SmsProviderSaveParam param);

  Boolean disableSmsProvider();

  Boolean disableMailProvider();

  EmailProviderConfigResult getMailProviderConfig();

  SmsProviderConfigResult getSmsProviderConfig();
}
