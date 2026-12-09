package cn.tolim.brainid.mgt.service.app.impl;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.mgt.pojo.result.app.AppTemplateResult;
import cn.tolim.brainid.mgt.service.app.AppTemplateService;
import java.util.*;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class AppTemplateServiceImpl implements AppTemplateService {

  @Override
  public List<AppTemplateResult> getAppTemplateList(AppType type, String name) {
    List<AppTemplateResult> results = new ArrayList<>();
    List<ApplicationService> list = applicationServiceLoader.getApplicationServiceList();
    if (StringUtils.isNotBlank(name)) {
      list =
          list.stream()
              .filter(applicationService -> applicationService.getName().contains(name))
              .toList();
    }
    for (ApplicationService protocol : list) {
      if (protocol.getType().equals(type)) {
        AppTemplateResult result = new AppTemplateResult();
        result.setProtocol(protocol.getProtocol());
        result.setCode(protocol.getCode());
        result.setDesc(protocol.getDescription());
        result.setIcon(protocol.getBase64Icon());
        result.setName(protocol.getName());
        result.setType(protocol.getType());
        results.add(result);
      }
    }
    return results;
  }

  @Override
  public Object getAppTemplateFormSchema(String code) {
    ApplicationService applicationService = applicationServiceLoader.getApplicationService(code);
    if (!Objects.isNull(applicationService)) {
      return applicationService.getFormSchema();
    }
    return new ArrayList<>();
  }

  private final ApplicationServiceLoader applicationServiceLoader;
}
