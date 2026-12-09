package cn.tolim.brainid.application.core.context;

public final class ApplicationContextHolder {
  private static final ThreadLocal<ApplicationContext> HOLDER = new ThreadLocal<>();

  private ApplicationContextHolder() {}

  public static ApplicationContext getApplicationContext() {
    return HOLDER.get();
  }

  public static void setContext(ApplicationContext applicationContext) {
    if (applicationContext == null) {
      resetContext();
    } else {
      HOLDER.set(applicationContext);
    }
  }

  public static void resetContext() {
    HOLDER.remove();
  }
}
