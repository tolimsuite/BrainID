package cn.tolim.brainid.communal.data.lifecycle;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class LifecycleConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}