package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.communal.entity.setting.MailTemplateEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.EmailTemplateResult;
import cn.tolim.brainid.mgt.pojo.save.setting.EmailCustomTemplateSaveParam;
import java.util.List;

public interface MailTemplateService extends SettingService {

  MailTemplateEntity getEmailTemplateByType(MailType type);

  MailTemplateEntity saveCustomEmailTemplate(MailType type, EmailCustomTemplateSaveParam param);

  EmailTemplateResult getEmailTemplate(MailType templateType);

  List<EmailTemplateListResult> getEmailTemplateList();

  void disableCustomEmailTemplate(MailType type);
}
