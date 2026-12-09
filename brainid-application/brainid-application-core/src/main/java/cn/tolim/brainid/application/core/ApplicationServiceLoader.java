package cn.tolim.brainid.application.core;

import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.application.core.exception.AppTemplateNotExistException;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.context.*;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApplicationServiceLoader implements ApplicationContextAware {

  private final Logger logger = LoggerFactory.getLogger(ApplicationServiceLoader.class);

  private Map<String, ApplicationService> loadMap = new HashMap<>(16);
  private ApplicationContext applicationContext;

  private final Map<String, ApplicationService> applicationServiceMap = new HashMap<>(16);

  @Override
  public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
    this.applicationContext = applicationContext;
    loadMap = applicationContext.getBeansOfType(ApplicationService.class);
  }

  public List<ApplicationService> getApplicationServiceList() {
    return loadMap.values().stream().toList();
  }

  public ApplicationService getApplicationService(String code) {
    ApplicationService impl = applicationServiceMap.get(code);
    if (!Objects.isNull(impl)) {
      return impl;
    }
    for (ApplicationService service : getApplicationServiceList()) {
      if (code.equals(service.getCode())) {
        applicationServiceMap.put(code, service);
        return service;
      }
    }
    throw new AppTemplateNotExistException();
  }

  public ApplicationService getApplicationServiceByAppId(String appId) {
    AppRepository repository = applicationContext.getBean(AppRepository.class);
    Optional<AppEntity> optional = repository.findById(appId);
    if (optional.isEmpty()) {
      throw new AppNotExistException();
    }
    AppEntity app = optional.get();
    return getApplicationService(app.getTemplate());
  }

  public ApplicationService getApplicationServiceByAppCode(String appCode) {
    AppRepository repository = applicationContext.getBean(AppRepository.class);
    Optional<AppEntity> optional = repository.findByCode(appCode);
    if (optional.isEmpty()) {
      throw new AppNotExistException();
    }
    AppEntity app = optional.get();
    return getApplicationService(app.getTemplate());
  }

  public void addApplicationService(List<String> beanNameList) {
    Map<String, ApplicationService> applicationServiceMap = new HashMap<>(16);
    for (String beanName : beanNameList) {
      applicationServiceMap.put(
          beanName, applicationContext.getBean(beanName, ApplicationService.class));
    }
    loadMap.putAll(applicationServiceMap);
  }
}
