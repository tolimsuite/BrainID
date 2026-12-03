package cn.tolim.brainid.communal.security.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnClass(name = "feign.RequestInterceptor")
public class FeignTokenRelayAutoConfiguration {

    @Bean
    public FeignTokenRelayInterceptor feignTokenRelayInterceptor() {
        return new FeignTokenRelayInterceptor();
    }
}
