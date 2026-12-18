package cn.tolim.brainid.support.context;

import cn.tolim.brainid.support.configrefresh.ConfigRefreshRequest;
import org.jspecify.annotations.NonNull;
import org.springframework.context.ApplicationContext;

public final class ApplicationContextHelp {

  private static ApplicationContext applicationContext;

  public static ApplicationContext getApplicationContext() {
    return applicationContext;
  }

  public static void setApplicationContext(@NonNull ApplicationContext applicationContext) {
    ApplicationContextHelp.applicationContext = applicationContext;
  }

  public static Object getBean(String name) {
    return getApplicationContext().getBean(name);
  }

  public static <T> T getBean(Class<T> clazz) {
    return getApplicationContext().getBean(clazz);
  }

  public static <T> T getBean(String name, Class<T> clazz) {
    return getApplicationContext().getBean(name, clazz);
  }

  public static void refresh(String beanName) {
    getApplicationContext().publishEvent(new ConfigRefreshRequest(beanName));
  }
}
