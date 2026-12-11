package cn.tolim.brainid.synchronizer.task;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.identitysource.core.IdentitySource;
import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.LockAspect;
import cn.tolim.brainid.support.lock.RedisLock;
import cn.tolim.brainid.support.trace.TraceUtils;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.AlternativeJdkIdGenerator;
import org.springframework.util.StopWatch;

@RequiredArgsConstructor
public class IdentitySourceSyncTask implements Runnable {
  private final AlternativeJdkIdGenerator idGenerator = new AlternativeJdkIdGenerator();
  private static final Logger logger = LoggerFactory.getLogger(IdentitySourceSyncTask.class);

  @Override
  public void run() {
    StopWatch stopWatch = new StopWatch();
    stopWatch.start();
    logger.info(Messages.get("log.synchronizer.task.starting", name));
    String traceId = idGenerator.generateId().toString();
    TraceUtils.put(traceId);
    String lockKey = LockAspect.getBrainIdLockKeyPrefix() + COLON + id;
    String lockToken = null;
    try {
      lockToken = redisLock.tryLock(lockKey, Duration.ofSeconds(1));
      if (lockToken != null) {
        identitySource.sync(TriggerType.JOB);
      }
    } finally {
      stopWatch.stop();
      if (lockToken != null) {
        redisLock.unlock(lockKey, lockToken);
      }
      TraceUtils.remove();
      logger.info(
          Messages.get(
              "log.synchronizer.task.finished", name, stopWatch.getTotalTimeMillis()));
    }
  }

  private final String id;

  private final String name;

  private final RedisLock redisLock;

  private final IdentitySource<? extends IdentitySourceConfig> identitySource;
}
