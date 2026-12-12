package cn.tolim.brainid.core.context;

import static cn.tolim.brainid.communal.constant.AuthnConstants.FE_LOGIN;
import static cn.tolim.brainid.communal.constant.ConfigBeanNameConstants.DEFAULT_SECURITY_FILTER_CHAIN;
import static cn.tolim.brainid.core.setting.MessageSettingConstants.MESSAGE_SMS_PROVIDER;
import static cn.tolim.brainid.core.setting.SecuritySettingConstants.*;

import cn.tolim.brainid.communal.entity.setting.SettingEntity;
import cn.tolim.brainid.communal.entity.setting.config.SmsConfig;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptContextHelp;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.mail.MailProviderConfig;
import cn.tolim.brainid.communal.message.sms.aliyun.AliyunSmsProviderConfig;
import cn.tolim.brainid.communal.message.sms.qiniu.QiNiuSmsProviderConfig;
import cn.tolim.brainid.communal.message.sms.tencent.TencentSmsProviderConfig;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.core.setting.MessageSettingConstants;
import cn.tolim.brainid.core.setting.SecuritySettingConstants;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.util.ContentSecurityPolicyUtils;
import com.shapesecurity.salvation2.Directives.SourceExpressionDirective;
import com.shapesecurity.salvation2.FetchDirectiveKind;
import com.shapesecurity.salvation2.Policy;
import com.shapesecurity.salvation2.Values.Host;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

public final class ContextService {

  private static final Logger logger = LoggerFactory.getLogger(ContextService.class);

  public static SmsConfig getSmsProviderConfig() {
    SettingEntity setting = getSettingRepository().findByName(MESSAGE_SMS_PROVIDER);
    if (!Objects.isNull(setting) && StringUtils.isNotBlank(setting.getValue())) {
      try {
        ObjectMapper objectMapper = EncryptionModule.defaultTypingMapper();
        SmsConfig config = objectMapper.readValue(setting.getValue(), SmsConfig.class);
        SmsProvider provider = config.getProvider();

        if (SmsProvider.ALIYUN.equals(provider)) {
          AliyunSmsProviderConfig smsConfig = (AliyunSmsProviderConfig) config.getConfig();
          smsConfig.setAccessKeySecret(EncryptContextHelp.decrypt(smsConfig.getAccessKeySecret()));
          return config;
        } else if (SmsProvider.TENCENT.equals(provider)) {
          TencentSmsProviderConfig smsConfig = (TencentSmsProviderConfig) config.getConfig();
          smsConfig.setSecretKey(EncryptContextHelp.decrypt(smsConfig.getSecretKey()));
          return config;
        } else if (SmsProvider.QINIU.equals(provider)) {
          QiNiuSmsProviderConfig smsConfig = (QiNiuSmsProviderConfig) config.getConfig();
          smsConfig.setSecretKey(EncryptContextHelp.decrypt(smsConfig.getSecretKey()));
          return config;
        }
        throw new BrainIdException(Messages.get("error.core.sms.provider_unsupported", provider));
      } catch (JacksonException e) {
        throw new RuntimeException(e);
      }
    }
    return new SmsConfig();
  }

  public static MailProviderConfig getMailProviderConfig() {
    try {
      SettingEntity setting =
          getSettingRepository().findByName(MessageSettingConstants.MESSAGE_PROVIDER_EMAIL);
      if (!Objects.isNull(setting) && StringUtils.isNotBlank(setting.getValue())) {
        String value = setting.getValue();
        ObjectMapper objectMapper = EncryptionModule.deserializerDecryptWithDefaultTyping();

        return objectMapper.readValue(value, MailProviderConfig.class);
      }
    } catch (JacksonException e) {
      throw new RuntimeException(e);
    }
    return null;
  }

  public static Integer getLoginFailureDuration() {
    SettingEntity setting =
        getSettingRepository().findByName(SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION);
    if (Objects.isNull(setting)) {
      return Integer.valueOf(
          SecuritySettingConstants.SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
              SECURITY_DEFENSE_POLICY_LOGIN_FAILURE_DURATION));
    }
    return Integer.valueOf(setting.getValue());
  }

  public static Integer getLoginFailureCount() {
    SettingEntity setting =
        getSettingRepository().findByName(SECURITY_DEFENSE_POLICY_FAILURE_COUNT);
    if (Objects.isNull(setting)) {
      return Integer.valueOf(
          SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(SECURITY_DEFENSE_POLICY_FAILURE_COUNT));
    }
    return Integer.valueOf(setting.getValue());
  }

  public static Integer getCodeValidTime() {
    SettingEntity setting = getSettingRepository().findByName(VERIFY_CODE_VALID_TIME);
    if (Objects.isNull(setting)) {
      return Integer.valueOf(SECURITY_BASIC_DEFAULT_SETTINGS.get(VERIFY_CODE_VALID_TIME));
    }
    return Integer.valueOf(setting.getValue());
  }

  public static Integer getAutoUnlockTime() {
    SettingEntity setting =
        getSettingRepository().findByName(SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME);
    if (Objects.isNull(setting)) {
      return Integer.valueOf(
          SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(SECURITY_DEFENSE_POLICY_AUTO_UNLOCK_TIME));
    }
    return Integer.valueOf(setting.getValue());
  }

  public static void addImgSrcHostContentSecurityPolicy(String value) {
    SettingEntity settingEntity =
        getSettingRepository().findByName(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY);
    String contentSecurityPolicy;
    if (Objects.isNull(settingEntity)) {
      settingEntity = new SettingEntity();
      settingEntity.setName(SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY);
      contentSecurityPolicy =
          SECURITY_DEFENSE_POLICY_DEFAULT_SETTINGS.get(
              SECURITY_DEFENSE_POLICY_CONTENT_SECURITY_POLICY);
    } else {
      contentSecurityPolicy = settingEntity.getValue();
    }
    Policy parse = ContentSecurityPolicyUtils.parse(contentSecurityPolicy);
    SourceExpressionDirective directive =
        parse.getFetchDirective(FetchDirectiveKind.ImgSrc).orElseThrow();
    Host host = Host.parseHost(value).orElseThrow();
    directive.removeHost(host);
    directive.addHost(
        host,
        (severity, message) -> {
          logger.error(Messages.get("log.core.csp.add_img_src_host_failed", message));
          throw new BrainIdException(message);
        });
    settingEntity.setValue(parse.toString());
    getSettingRepository().save(settingEntity);
    ApplicationContextHelp.refresh(DEFAULT_SECURITY_FILTER_CHAIN);
  }

  public static String getMgtPublicBaseUrl() {
    return getSupportProperties().getServer().getMgtPublicBaseUrl();
  }

  public static String getAuthPublicBaseUrl() {
    return getSupportProperties().getServer().getAuthPublicBaseUrl();
  }

  public static String getOidcPublicBaseUrl() {
    return getSupportProperties().getServer().getAuthPublicBaseUrl();
  }

  public static String getAuthLoginUrl() {
    return getSupportProperties().getServer().getAuthPublicBaseUrl() + FE_LOGIN;
  }

  public static String getPortalPublicBaseUrl() {
    return getSupportProperties().getServer().getPortalPublicBaseUrl();
  }

  public static String getOpenApiPublicBaseUrl() {
    return getSupportProperties().getServer().getOpenApiPublicBaseUrl();
  }

  public static String getPortalLoginUrl() {
    return getSupportProperties().getServer().getPortalPublicBaseUrl() + FE_LOGIN;
  }

  public static SettingRepository getSettingRepository() {
    return ApplicationContextHelp.getBean(SettingRepository.class);
  }

  public static SupportProperties getSupportProperties() {
    return ApplicationContextHelp.getBean(SupportProperties.class);
  }
}
