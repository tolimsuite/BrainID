package cn.tolim.brainid.mgt.converter.setting;

import static cn.tolim.brainid.core.message.mail.MailUtils.readEmailContent;
import static org.springframework.web.util.HtmlUtils.htmlEscape;
import static org.springframework.web.util.HtmlUtils.htmlUnescape;

import cn.tolim.brainid.communal.entity.setting.MailTemplateEntity;
import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateResult;
import cn.tolim.brainid.mgt.pojo.save.setting.EmailCustomTemplateSaveParam;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class MailTemplateConverter {

  public EmailTemplateResult entityConvertToEmailTemplateDetailResult(MailTemplateEntity template) {
    if (template == null) {
      return null;
    }
    EmailTemplateResult result = new EmailTemplateResult();
    result.setCustom(Boolean.TRUE);
    result.setDesc(template.getType().getDesc());
    result.setName(template.getType().getName());
    result.setContent(htmlUnescape(template.getContent()));
    return result;
  }

  public MailTemplateEntity emailTemplateConfigSaveParamConvertToEntity(
      EmailCustomTemplateSaveParam param) {
    MailTemplateEntity entity = new MailTemplateEntity();
    entity.setSender(param.getSender());
    entity.setSubject(param.getSubject());
    entity.setContent(htmlEscape(param.getContent()));
    return entity;
  }

  public List<EmailTemplateListResult> mailTemplateTypeConvertToEmailTemplateListResult(
      List<MailType> values, List<MailTemplateEntity> entities) {
    List<EmailTemplateListResult> results = new ArrayList<>();
    for (MailType value : values) {
      EmailTemplateListResult cipher = new EmailTemplateListResult();
      cipher.setCode(value.getCode());
      cipher.setName(value.getName());
      cipher.setDescription(value.getDesc());
      cipher.setContent(htmlUnescape(readEmailContent(value.getContent(Language.EN))));
      results.add(cipher);
    }
    for (EmailTemplateListResult result : results) {
      for (MailTemplateEntity entity : entities) {
        if (result.getCode().equals(entity.getType().getCode())) {
          result.setCustom(true);
          result.setContent(htmlUnescape(entity.getContent()));
        }
      }
    }
    return results;
  }

  public EmailTemplateResult mailTemplateTypeConvertToEmailTemplateDetailResult(
      MailType templateType) {
    EmailTemplateResult result = new EmailTemplateResult();
    result.setContent(htmlUnescape(readEmailContent(templateType.getContent(Language.EN))));
    result.setDesc(templateType.getDesc());
    result.setSender(templateType.getSender(Language.EN));
    result.setSubject(templateType.getSubject(Language.EN));
    result.setCustom(false);
    return result;
  }
}
