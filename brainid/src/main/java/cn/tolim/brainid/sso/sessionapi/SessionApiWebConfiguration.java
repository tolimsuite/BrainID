package cn.tolim.brainid.sso.sessionapi;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SessionApiWebConfiguration implements WebMvcConfigurer {

    private final SessionListAccessInterceptor sessionListAccessInterceptor;

    public SessionApiWebConfiguration(SessionListAccessInterceptor sessionListAccessInterceptor) {
        this.sessionListAccessInterceptor = sessionListAccessInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(sessionListAccessInterceptor)
                .addPathPatterns(SessionListAccessInterceptor.LIST_PATH);
    }
}