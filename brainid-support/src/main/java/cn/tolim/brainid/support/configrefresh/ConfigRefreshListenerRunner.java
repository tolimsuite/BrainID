package cn.tolim.brainid.support.configrefresh;

import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.i18n.Messages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.context.scope.refresh.RefreshScope;
import org.springframework.stereotype.Component;

@Component
public class ConfigRefreshListenerRunner {

  public static final String REFRESH_ALL = "__REFRESH_ALL__";

  private final Logger logger = LoggerFactory.getLogger(ConfigRefreshListenerRunner.class);

  public void refresh(String beanName) {
    logger.info(Messages.get("log.support.config.refresh"));
    RefreshScope bean = ApplicationContextHelp.getBean(RefreshScope.class);
    if (REFRESH_ALL.equals(beanName)) {
      bean.refreshAll();
      return;
    }
    bean.refresh(beanName);
  }
}
