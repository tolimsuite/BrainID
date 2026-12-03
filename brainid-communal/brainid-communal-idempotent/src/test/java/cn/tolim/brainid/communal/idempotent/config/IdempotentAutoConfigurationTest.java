package cn.tolim.brainid.communal.idempotent.config;

import cn.tolim.brainid.communal.idempotent.aspect.IdempotentAspect;
import cn.tolim.brainid.communal.idempotent.aspect.IdempotentInterceptor;
import cn.tolim.brainid.communal.idempotent.store.IdempotentStore;
import cn.tolim.brainid.communal.idempotent.store.InMemoryIdempotentStore;
import cn.tolim.brainid.communal.idempotent.store.RedissonIdempotentStore;
import org.junit.jupiter.api.Test;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class IdempotentAutoConfigurationTest {

    @Test
    void skipsStoreAspectAndInterceptorWithoutRedissonClientOrCustomStore() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(IdempotentAutoConfiguration.class);
            context.refresh();

            assertThat(context.getBeansOfType(IdempotentStore.class)).isEmpty();
            assertThat(context.getBeansOfType(IdempotentAspect.class)).isEmpty();
            assertThat(context.getBeansOfType(IdempotentInterceptor.class)).isEmpty();
        }
    }

    @Test
    void usesCustomStoreWithoutRedissonClient() {
        InMemoryIdempotentStore store = new InMemoryIdempotentStore();
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(IdempotentStore.class, () -> store);
            context.register(IdempotentAutoConfiguration.class);
            context.refresh();

            assertThat(context.getBean(IdempotentStore.class)).isSameAs(store);
            assertThat(context.getBean(IdempotentAspect.class)).isNotNull();
            assertThat(context.getBean(IdempotentInterceptor.class)).isNotNull();
        }
    }

    @Test
    void usesRedissonStoreWhenClientExists() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(RedissonClient.class, () -> mock(RedissonClient.class));
            context.register(IdempotentAutoConfiguration.class);
            context.refresh();

            assertThat(context.getBean(IdempotentStore.class)).isInstanceOf(RedissonIdempotentStore.class);
            assertThat(context.getBean(IdempotentAspect.class)).isNotNull();
            assertThat(context.getBean(IdempotentInterceptor.class)).isNotNull();
        }
    }

    @Test
    void registersServletMvcConfigurerWhenWebContextIsActive() {
        try (AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            context.register(RedissonClientConfiguration.class, IdempotentAutoConfiguration.class);
            context.refresh();

            assertThat(context.getBean(IdempotentInterceptor.class)).isNotNull();
            assertThat(context.getBeansOfType(WebMvcConfigurer.class)).isNotEmpty();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class RedissonClientConfiguration {

        @Bean
        RedissonClient redissonClient() {
            return mock(RedissonClient.class);
        }
    }
}
