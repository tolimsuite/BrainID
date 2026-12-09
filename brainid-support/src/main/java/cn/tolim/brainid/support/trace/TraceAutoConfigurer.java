package cn.tolim.brainid.support.trace;

import java.io.Serializable;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class TraceAutoConfigurer implements AsyncConfigurer, Serializable {
  private static final long serialVersionUID = 7134677505437854819L;

  private final ThreadPoolTaskExecutor executor =
      MdcThreadPoolTaskExecutor.newWithInheritedMdc(8, 32, 1, TimeUnit.MINUTES, 1000);

  @Bean(name = {"mdcThreadPoolTaskExecutor", "applicationTaskExecutor"})
  public AsyncTaskExecutor mdcThreadPoolTaskExecutor() {
    executor.setMaxPoolSize(10);
    return executor;
  }

  @Override
  public Executor getAsyncExecutor() {
    return executor;
  }
}
