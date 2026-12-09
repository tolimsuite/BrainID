package cn.tolim.brainid.mgt.service.setting.impl;

import static cn.tolim.brainid.core.setting.MessageSettingConstants.SETTING_EMAIL_TEMPLATE_CACHE_NAME;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_BY;
import static cn.tolim.brainid.support.repository.base.BaseEntity.LAST_MODIFIED_TIME;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.setting.MailTemplateEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.repository.setting.MailTemplateRepository;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.converter.setting.MailTemplateConverter;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateResult;
import cn.tolim.brainid.mgt.pojo.save.setting.EmailCustomTemplateSaveParam;
import cn.tolim.brainid.mgt.service.setting.MailTemplateService;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.util.BeanUtils;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@CacheConfig(cacheNames = SETTING_EMAIL_TEMPLATE_CACHE_NAME)
public class MailTemplateServiceImpl extends SettingServiceImpl implements MailTemplateService {

  private final Logger logger = LoggerFactory.getLogger(MailTemplateServiceImpl.class);

  @Override
  @Cacheable(key = "#type.code", unless = "#result == null")
  public MailTemplateEntity getEmailTemplateByType(MailType type) {
    return mailTemplateRepository.findByType(type);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  @CachePut(key = "#result.type.code", unless = "#result == null")
  public MailTemplateEntity saveCustomEmailTemplate(
      MailType type, EmailCustomTemplateSaveParam param) {

    MailTemplateEntity entity =
        messageDataConverter.emailTemplateConfigSaveParamConvertToEntity(param);
    entity.setType(type);

    MailTemplateEntity template = getSelf().getEmailTemplateByType(type);
    if (!Objects.isNull(template)) {
      BeanUtils.merge(entity, template, LAST_MODIFIED_BY, LAST_MODIFIED_TIME);
      return mailTemplateRepository.save(template);
    }
    entity = mailTemplateRepository.save(entity);
    AuditContext.setTarget(
        Target.builder()
            .id(entity.getId())
            .name(entity.getType().getName())
            .type(TargetType.MAIL_TEMPLATE)
            .build());
    return entity;
  }

  @Override
  public EmailTemplateResult getEmailTemplate(MailType templateType) {

    MailTemplateEntity template = getSelf().getEmailTemplateByType(templateType);

    EmailTemplateResult result;
    if (Objects.isNull(template)) {
      result =
          messageDataConverter.mailTemplateTypeConvertToEmailTemplateDetailResult(templateType);
    } else {
      result = messageDataConverter.entityConvertToEmailTemplateDetailResult(template);
    }
    return result;
  }

  @Override
  public List<EmailTemplateListResult> getEmailTemplateList() {

    List<MailType> values = Arrays.asList(MailType.values());

    List<MailTemplateEntity> lists = mailTemplateRepository.findAll();
    return messageDataConverter.mailTemplateTypeConvertToEmailTemplateListResult(values, lists);
  }

  @Override
  @CacheEvict(key = "#type.code")
  public void disableCustomEmailTemplate(MailType type) {
    mailTemplateRepository.deleteByType(type);
  }

  private MailTemplateService getSelf() {
    return ApplicationContextHelp.getBean(MailTemplateService.class);
  }

  private final MailTemplateConverter messageDataConverter;

  private final MailTemplateRepository mailTemplateRepository;

  public MailTemplateServiceImpl(
      SettingRepository settingsRepository,
      MailTemplateConverter messageDataConverter,
      MailTemplateRepository mailTemplateRepository) {
    super(settingsRepository);
    this.messageDataConverter = messageDataConverter;
    this.mailTemplateRepository = mailTemplateRepository;
  }
}
