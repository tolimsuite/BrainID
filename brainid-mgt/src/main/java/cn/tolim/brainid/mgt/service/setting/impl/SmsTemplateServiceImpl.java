package cn.tolim.brainid.mgt.service.setting.impl;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.repository.setting.SettingRepository;
import cn.tolim.brainid.mgt.pojo.result.setting.SmsTemplateListResult;
import cn.tolim.brainid.mgt.service.setting.SmsTemplateService;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import org.springframework.stereotype.Service;

@Service
public class SmsTemplateServiceImpl extends SettingServiceImpl implements SmsTemplateService {

  @Override
  public List<SmsTemplateListResult> getSmsTemplateList(Language language) {
    ResourceBundle resourceBundle =
        ResourceBundle.getBundle("sms/template/sms-template", new Locale(language.getLocale()));
    List<SmsTemplateListResult> results = Lists.newArrayList();
    SmsType[] values = SmsType.values();

    for (SmsType type : values) {
      SmsTemplateListResult result = new SmsTemplateListResult();
      String content = resourceBundle.getString(type.getCode());
      result.setContent(content);
      result.setType(type);
      result.setName(type.getDesc());
      result.setLanguage(Language.getType(resourceBundle.getLocale().getLanguage()));
      results.add(result);
    }
    return results;
  }

  public SmsTemplateServiceImpl(SettingRepository settingsRepository) {
    super(settingsRepository);
  }
}
