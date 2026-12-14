package cn.tolim.brainid.synchronizer.task;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.identitysource.core.IdentitySource;
import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.lock.RedisLock;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.context.ApplicationContext;

class IdentitySourceSyncTaskTest {

  private final RedisLock redisLock = mock(RedisLock.class);
  private final IdentitySource<? extends IdentitySourceConfig> identitySource =
      mock(IdentitySource.class);

  @BeforeEach
  void setUpCacheProperties() {
    CacheProperties cacheProperties = new CacheProperties();
    cacheProperties.getRedis().setKeyPrefix("brainid");
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    when(applicationContext.getBean(CacheProperties.class)).thenReturn(cacheProperties);
    ApplicationContextHelp.setApplicationContext(applicationContext);
  }

  @Test
  void synchronizesSourceWhenLockIsAcquired() {
    RedisLock.Lease lease = mock(RedisLock.Lease.class);
    when(redisLock.tryLockWithRenewal(anyString(), any(Duration.class))).thenReturn(lease);
    IdentitySourceSyncTask task =
        new IdentitySourceSyncTask("source-id", "source-name", redisLock, identitySource);

    task.run();

    verify(identitySource).sync(TriggerType.JOB);
    verify(lease).close();
  }

  @Test
  void skipsSynchronizationWhenLockIsHeld() {
    when(redisLock.tryLockWithRenewal(anyString(), any(Duration.class))).thenReturn(null);
    IdentitySourceSyncTask task =
        new IdentitySourceSyncTask("source-id", "source-name", redisLock, identitySource);

    task.run();

    verify(identitySource, never()).sync(any());
    verify(redisLock, never()).unlock(anyString(), anyString());
  }
}
