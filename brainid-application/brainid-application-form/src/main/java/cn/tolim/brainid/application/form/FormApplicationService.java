package cn.tolim.brainid.application.form;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.form.model.FormProtocolConfig;

public interface FormApplicationService extends ApplicationService {

  FormProtocolConfig getProtocolConfig(String appCode);
}
