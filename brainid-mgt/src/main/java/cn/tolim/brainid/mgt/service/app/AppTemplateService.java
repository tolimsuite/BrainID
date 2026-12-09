package cn.tolim.brainid.mgt.service.app;

import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.mgt.pojo.result.app.AppTemplateResult;
import java.util.List;

public interface AppTemplateService {

  List<AppTemplateResult> getAppTemplateList(AppType type, String name);

  Object getAppTemplateFormSchema(String code);
}
