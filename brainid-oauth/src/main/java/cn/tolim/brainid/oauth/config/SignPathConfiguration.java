package cn.tolim.brainid.oauth.config;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SignPathConfiguration implements WebMvcConfigurer {

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        HandlerTypePredicate interactive = HandlerTypePredicate.builder()
                .basePackage("cn.tolim.brainid.communal.authentication.captcha.endpoint")
                .basePackage("cn.tolim.brainid.communal.authentication.social.endpoint")
                .basePackage("cn.tolim.brainid.communal.authentication.provider.passkey.endpoint")
                .build();
        configurer.addPathPrefix(ApiVersion.PREFIX + "/sign", interactive);
    }
}
