package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.core.context.ContextService.getSmsProviderConfig;
import static cn.tolim.brainid.core.setting.MessageSettingConstants.MESSAGE_PROVIDER_EMAIL;
import static cn.tolim.brainid.core.setting.MessageSettingConstants.MESSAGE_SMS_PROVIDER;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.entity.setting.config.SmsConfig;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptContextHelp;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.mail.MailProviderConfig;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import cn.tolim.brainid.communal.message.sms.aliyun.AliyunSmsProviderConfig;
import cn.tolim.brainid.communal.message.sms.qiniu.QiNiuSmsProviderConfig;
import cn.tolim.brainid.communal.message.sms.tencent.TencentSmsProviderConfig;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.result.setting.SmsProviderConfigResult;
import cn.tolim.brainid.mgt.pojo.save.setting.MailProviderSaveParam;
import cn.tolim.brainid.mgt.pojo.save.setting.SmsProviderSaveParam;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.ValidationException;
import java.util.Objects;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class MessageSettingConverter {

  private static final ObjectMapper OBJECT_MAPPER = EncryptionModule.defaultTypingMapper();
  private static final ObjectMapper CONFIG_MAPPER = EncryptionModule.plainMapper();

  public SettingEntity mailProviderConfigToEntity(MailProviderSaveParam param) {
    SettingEntity entity = new SettingEntity();
    entity.setName(MESSAGE_PROVIDER_EMAIL);
    String desc = MessageNoticeChannel.MAIL.getDesc() + param.getProvider().getName();
    MailProviderConfig mailProviderConfig = buildMailProviderConfig(param);
    ValidationHelp.ValidationResult<?> validationResult =
        ValidationHelp.validateEntity(mailProviderConfig);
    if (Objects.requireNonNull(validationResult).isHasErrors()) {
      throw new ValidationException(validationResult.getMessage());
    }
    try {
      entity.setValue(OBJECT_MAPPER.writeValueAsString(mailProviderConfig));
    } catch (JacksonException e) {
      throw new BrainIdException(Messages.get("error.mgt.mail.serialize_failed"), e);
    }
    entity.setDesc(desc);
    return entity;
  }

  private MailProviderConfig buildMailProviderConfig(MailProviderSaveParam param) {
    MailProviderConfig config = new MailProviderConfig();
    config.setUsername(param.getUsername());
    config.setSecret(EncryptContextHelp.encrypt(param.getSecret()));
    config.setProvider(param.getProvider());
    config.setLanguage(param.getLanguage());
    if (MailProvider.CUSTOMIZE == param.getProvider()) {
      config.setSmtpUrl(param.getSmtpUrl());
      config.setPort(param.getPort());
      config.setSafetyType(param.getSafetyType());
    } else {
      config.setSmtpUrl(param.getProvider().getSmtpUrl());
      config.setPort(param.getProvider().getSslPort());
      config.setSafetyType(MailSafetyType.SSL);
    }
    return config;
  }

  public SettingEntity smsProviderConfigToEntity(SmsProviderSaveParam param) {
    ValidationHelp.ValidationResult<?> validationResult;
    String desc = MessageNoticeChannel.SMS.getDesc();
    SmsProviderConfig providerConfig = new SmsProviderConfig();
    if (SmsProvider.QINIU.equals(param.getProvider())) {
      QiNiuSmsProviderConfig config =
          CONFIG_MAPPER.convertValue(param.getConfig(), QiNiuSmsProviderConfig.class);
      validationResult = ValidationHelp.validateEntity(config);
      providerConfig = config;
      desc = desc + SmsProvider.QINIU.getDesc();
      config.setSecretKey(EncryptContextHelp.encrypt(config.getSecretKey()));
    } else if (SmsProvider.ALIYUN.equals(param.getProvider())) {
      AliyunSmsProviderConfig config =
          CONFIG_MAPPER.convertValue(param.getConfig(), AliyunSmsProviderConfig.class);
      validationResult = ValidationHelp.validateEntity(config);
      providerConfig = config;
      desc = desc + SmsProvider.ALIYUN.getDesc();
      config.setAccessKeySecret(
          EncryptContextHelp.encrypt(config.getAccessKeySecret()));
    } else if (SmsProvider.TENCENT.equals(param.getProvider())) {
      TencentSmsProviderConfig config =
          CONFIG_MAPPER.convertValue(param.getConfig(), TencentSmsProviderConfig.class);
      validationResult = ValidationHelp.validateEntity(config);
      providerConfig = config;
      desc = desc + SmsProvider.TENCENT.getDesc();
      config.setSecretKey(EncryptContextHelp.encrypt(config.getSecretKey()));
    } else {
      throw new BrainIdException(Messages.get("error.mgt.sms.unsupported_provider"));
    }
    if (Objects.requireNonNull(validationResult).isHasErrors()) {
      throw new ValidationException(validationResult.getMessage());
    }
    SmsConfig smsConfig = new SmsConfig();
    smsConfig.setConfig(providerConfig);
    smsConfig.setProvider(param.getProvider());
    smsConfig.setLanguage(param.getLanguage());
    smsConfig.setTemplates(param.getTemplates());
    SettingEntity entity = new SettingEntity();
    entity.setName(MESSAGE_SMS_PROVIDER);
    try {
      entity.setValue(OBJECT_MAPPER.writeValueAsString(smsConfig));
    } catch (JacksonException e) {
      throw new BrainIdException(Messages.get("error.mgt.sms.serialize_failed"), e);
    }
    entity.setDesc(desc);
    return entity;
  }

  public EmailProviderConfigResult entityToMailProviderConfig(SettingEntity entity) {
    try {
      if (Objects.isNull(entity)) {
        return EmailProviderConfigResult.builder().enabled(false).build();
      }
      MailProviderConfig setting =
          OBJECT_MAPPER.readValue(entity.getValue(), MailProviderConfig.class);
      return EmailProviderConfigResult.builder()
          .provider(setting.getProvider())
          .port(setting.getPort())
          .safetyType(setting.getSafetyType())
          .username(setting.getUsername())
          .secret(setting.getSecret())
          .smtpUrl(setting.getSmtpUrl())
          .language(setting.getLanguage() == null ? Language.ZH : setting.getLanguage())
          .enabled(true)
          .build();
    } catch (JacksonException e) {
      throw new BrainIdException(Messages.get("error.mgt.mail.parse_failed"), e);
    }
  }

  public SmsProviderConfigResult entityToSmsProviderConfig(SettingEntity entity) {
    if (Objects.isNull(entity)) {
      return SmsProviderConfigResult.builder().enabled(false).build();
    }
    SmsConfig config = getSmsProviderConfig();
    Language language = config.getLanguage() == null ? Language.ZH : config.getLanguage();
    return SmsProviderConfigResult.builder()
        .enabled(true)
        .language(language.getLocale())
        .templates(config.getTemplates())
        .provider(config.getProvider())
        .config(config.getConfig())
        .build();
  }
}
