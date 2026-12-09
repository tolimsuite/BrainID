package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.MAIL_PROVIDER_SEND;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.SMS_PROVIDER_SEND;
import static cn.tolim.brainid.core.setting.MessageSettingConstants.MESSAGE_PROVIDER_EMAIL;
import static cn.tolim.brainid.core.setting.MessageSettingConstants.MESSAGE_SMS_PROVIDER;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.converter.setting.MessageSettingConverter;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.result.setting.SmsProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.MailProviderSaveParam;
import cn.tolim.brainid.mgt.pojo.save.setting.SmsProviderSaveParam;
import cn.tolim.brainid.mgt.service.setting.MessageSettingService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import org.springframework.stereotype.Service;

@Service
public class MessageSettingServiceImpl extends SettingServiceImpl implements MessageSettingService {

  @Override
  public Boolean saveMailProviderConfig(MailProviderSaveParam param) {
    SettingEntity entity = messageSettingConverter.mailProviderConfigToEntity(param);
    Boolean setting = saveSetting(entity);
    ApplicationContextHelp.refresh(MAIL_PROVIDER_SEND);
    return setting;
  }

  @Override
  public Boolean saveSmsProviderConfig(SmsProviderSaveParam param) {
    SettingEntity entity = messageSettingConverter.smsProviderConfigToEntity(param);
    Boolean setting = saveSetting(entity);
    ApplicationContextHelp.refresh(SMS_PROVIDER_SEND);
    return setting;
  }

  @Override
  public Boolean disableSmsProvider() {
    Boolean setting = removeSetting(MESSAGE_SMS_PROVIDER);

    ApplicationContextHelp.refresh(SMS_PROVIDER_SEND);
    return setting;
  }

  @Override
  public Boolean disableMailProvider() {
    Boolean setting = removeSetting(MESSAGE_PROVIDER_EMAIL);

    ApplicationContextHelp.refresh(MAIL_PROVIDER_SEND);
    return setting;
  }

  @Override
  public EmailProviderConfigResult getMailProviderConfig() {
    SettingEntity entity = getSetting(MESSAGE_PROVIDER_EMAIL);
    return messageSettingConverter.entityToMailProviderConfig(entity);
  }

  @Override
  public SmsProviderConfigResult getSmsProviderConfig() {
    SettingEntity entity = getSetting(MESSAGE_SMS_PROVIDER);
    return messageSettingConverter.entityToSmsProviderConfig(entity);
  }

  private final MessageSettingConverter messageSettingConverter;

  public MessageSettingServiceImpl(
      SettingRepository settingsRepository, MessageSettingConverter messageSettingConverter) {
    super(settingsRepository);
    this.messageSettingConverter = messageSettingConverter;
  }
}
