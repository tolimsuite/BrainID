package cn.tolim.brainid.communal.idempotent.config;

import cn.tolim.brainid.communal.idempotent.aspect.IdempotentAspect;
import cn.tolim.brainid.communal.idempotent.aspect.IdempotentInterceptor;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentKeyResolver;
import cn.tolim.brainid.communal.idempotent.store.IdempotentStore;
import cn.tolim.brainid.communal.idempotent.store.RedissonIdempotentStore;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@AutoConfiguration(afterName = {
        "org.redisson.spring.starter.RedissonAutoConfiguration",
        "org.redisson.spring.starter.RedissonAutoConfigurationV2"
})
@ConditionalOnClass(RedissonClient.class)
@EnableConfigurationProperties(IdempotentProperties.class)
public class IdempotentAutoConfiguration {

    @Bean
    @ConditionalOnBean(RedissonClient.class)
    @ConditionalOnMissingBean(IdempotentStore.class)
    public IdempotentStore idempotentStore(RedissonClient redissonClient) {
        return new RedissonIdempotentStore(redissonClient);
    }

    @Bean
    @ConditionalOnMissingBean(IdempotentKeyResolver.class)
    public IdempotentKeyResolver idempotentKeyResolver() {
        return new IdempotentKeyResolver();
    }

    @Bean
    @ConditionalOnBean(IdempotentStore.class)
    @ConditionalOnMissingBean(IdempotentAspect.class)
    public IdempotentAspect idempotentAspect(
            IdempotentStore idempotentStore,
            IdempotentProperties properties,
            IdempotentKeyResolver keyResolver) {
        return new IdempotentAspect(idempotentStore, properties, keyResolver);
    }

    @Bean
    @ConditionalOnBean(IdempotentStore.class)
    @ConditionalOnMissingBean(IdempotentInterceptor.class)
    public IdempotentInterceptor idempotentInterceptor(
            IdempotentStore idempotentStore,
            IdempotentProperties properties,
            IdempotentKeyResolver keyResolver) {
        return new IdempotentInterceptor(idempotentStore, properties, keyResolver);
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnClass({DispatcherServlet.class, WebMvcConfigurer.class})
    @ConditionalOnBean(IdempotentInterceptor.class)
    public WebMvcConfigurer idempotentWebMvcConfigurer(IdempotentInterceptor idempotentInterceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(idempotentInterceptor).addPathPatterns("/" + "**");
            }
        };
    }
}
