package cn.tolim.brainid.support.trace;

import java.io.Serializable;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class TraceAutoConfigurer implements Serializable {
  private static final long serialVersionUID = 7134677505437854819L;

  @Bean
  public AsyncTaskExecutor mdcThreadPoolTaskExecutor() {
    ThreadPoolTaskExecutor executor =
        MdcThreadPoolTaskExecutor.newWithInheritedMdc(8, 32, 1, TimeUnit.MINUTES, 1000);
    executor.setMaxPoolSize(10);
    return executor;
  }
}
