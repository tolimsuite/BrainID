package cn.tolim.brainid.support.trace;

import lombok.Data;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;
import org.springframework.util.JdkIdGenerator;

@Data
@Aspect
@Component
public class TraceAspect {

  public static final String TRACE_ID = "TRACE_ID";
  private final JdkIdGenerator jdkIdGenerator = new JdkIdGenerator();

  @Before(value = "@annotation(trace)")
  public void logBefore(final JoinPoint joinPoint, Trace trace) {

    TraceUtils.put(jdkIdGenerator.generateId().toString());
  }

  @After(value = "@annotation(trace)")
  public void logDoAfterReturning(Trace trace) {

    TraceUtils.remove();
  }
}
