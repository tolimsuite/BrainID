package cn.tolim.brainid.support.lock;

import java.time.Duration;
import java.util.concurrent.ScheduledFuture;

public interface LockRenewalScheduler extends AutoCloseable {

  ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Duration delay);

  @Override
  void close();
}
