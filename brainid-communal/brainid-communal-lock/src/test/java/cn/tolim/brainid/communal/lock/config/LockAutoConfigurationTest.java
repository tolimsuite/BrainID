package cn.tolim.brainid.communal.lock.config;

import cn.tolim.brainid.communal.lock.contract.DistributedLock;
import cn.tolim.brainid.communal.lock.distributed.RedissonDistributedLock;
import org.junit.jupiter.api.Test;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class LockAutoConfigurationTest {

    @Test
    void doesNotCreateDistributedLockWithoutRedissonClient() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(LockAutoConfiguration.class);
            context.refresh();

            assertThat(context.getBeansOfType(DistributedLock.class)).isEmpty();
        }
    }

    @Test
    void createsDistributedLockWhenRedissonClientExists() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(RedissonClient.class, () -> mock(RedissonClient.class));
            context.register(LockAutoConfiguration.class);
            context.refresh();

            assertThat(context.getBean(DistributedLock.class)).isInstanceOf(RedissonDistributedLock.class);
        }
    }

    @Test
    void backsOffWhenConsumerProvidesDistributedLock() {
        DistributedLock customLock = mock(DistributedLock.class);
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(RedissonClient.class, () -> mock(RedissonClient.class));
            context.registerBean(DistributedLock.class, () -> customLock);
            context.register(LockAutoConfiguration.class);
            context.refresh();

            assertThat(context.getBean(DistributedLock.class)).isSameAs(customLock);
        }
    }
}
