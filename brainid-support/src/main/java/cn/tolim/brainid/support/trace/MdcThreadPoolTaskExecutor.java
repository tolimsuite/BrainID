package cn.tolim.brainid.support.trace;

import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.slf4j.MDC;
import org.springframework.lang.NonNull;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

public class MdcThreadPoolTaskExecutor extends ThreadPoolTaskExecutor {

  private static final long serialVersionUID = 1735074699085892566L;
  private final boolean useFixedContext;
  private final Map<String, String> fixedContext;

  private MdcThreadPoolTaskExecutor(
      Map<String, String> fixedContext,
      int corePoolSize,
      int maximumPoolSize,
      long keepAliveTime,
      TimeUnit unit,
      int queueCapacity) {
    setCorePoolSize(corePoolSize);
    setMaxPoolSize(maximumPoolSize);
    setKeepAliveSeconds((int) unit.toSeconds(keepAliveTime));
    setQueueCapacity(queueCapacity);
    this.fixedContext = fixedContext;
    useFixedContext = (fixedContext != null);
  }

  public static MdcThreadPoolTaskExecutor newWithInheritedMdc(
      int corePoolSize, int maximumPoolSize, long keepAliveTime, TimeUnit unit, int queueCapacity) {
    return new MdcThreadPoolTaskExecutor(
        null, corePoolSize, maximumPoolSize, keepAliveTime, unit, queueCapacity);
  }

  private static <T> Callable<T> wrap(final Callable<T> task, final Map<String, String> context) {
    return () -> {
      Map<String, String> previous = MDC.getCopyOfContextMap();
      if (context == null) {
        MDC.clear();
      } else {
        MDC.setContextMap(context);
      }
      try {
        return task.call();
      } finally {
        if (previous == null) {
          MDC.clear();
        } else {
          MDC.setContextMap(previous);
        }
      }
    };
  }

  private static Runnable wrap(final Runnable runnable, final Map<String, String> context) {
    return () -> {
      Map<String, String> previous = MDC.getCopyOfContextMap();
      if (context == null) {
        MDC.clear();
      } else {
        MDC.setContextMap(context);
      }
      try {
        runnable.run();
      } finally {
        if (previous == null) {
          MDC.clear();
        } else {
          MDC.setContextMap(previous);
        }
      }
    };
  }

  private Map<String, String> getContextForTask() {
    return useFixedContext ? fixedContext : MDC.getCopyOfContextMap();
  }

  @Override
  public void execute(@NonNull Runnable command) {
    super.execute(wrap(command, getContextForTask()));
  }

  @NonNull
  @Override
  public Future<?> submit(@NonNull Runnable task) {
    return super.submit(wrap(task, getContextForTask()));
  }

  @NonNull
  @Override
  public <T> Future<T> submit(@NonNull Callable<T> task) {
    return super.submit(wrap(task, getContextForTask()));
  }
}
