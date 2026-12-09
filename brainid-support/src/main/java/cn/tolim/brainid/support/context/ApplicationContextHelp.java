package cn.tolim.brainid.support.context;

import cn.tolim.brainid.support.configrefresh.ConfigRefreshListenerRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.lang.NonNull;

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

  @Deprecated
  private static void refresh() {
    ApplicationContextHelp.getBean(StringRedisTemplate.class)
        .convertAndSend(
            ConfigRefreshListenerRunner.CONFIG_REFRESH, ConfigRefreshListenerRunner.REFRESH_ALL);
  }

  public static void refresh(String beanName) {
    ApplicationContextHelp.getBean(StringRedisTemplate.class)
        .convertAndSend(ConfigRefreshListenerRunner.CONFIG_REFRESH, beanName);
  }
}
