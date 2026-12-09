package cn.tolim.brainid.support.preview;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.core.Ordered;

@Aspect
public class DemoEnvAspect implements Ordered {

  private final boolean isOpen;

  public DemoEnvAspect(boolean demo) {
    this.isOpen = demo;
  }

  @Pointcut(value = "@annotation(environment)")
  public void log(Preview environment) {}

  @Before(value = "log(environment)", argNames = "joinPoint,environment")
  public void demoBefore(JoinPoint joinPoint, Preview environment) {

    if (isOpen) {
      throw new DemoEnvDoesNotAllowOperationException();
    }
  }

  @Override
  public int getOrder() {
    return HIGHEST_PRECEDENCE + 100;
  }
}
