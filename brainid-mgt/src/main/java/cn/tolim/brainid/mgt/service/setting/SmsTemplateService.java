package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.mgt.pojo.result.setting.SmsTemplateListResult;
import java.util.List;

public interface SmsTemplateService extends SettingService {

  List<SmsTemplateListResult> getSmsTemplateList(Language language);
}
