package cn.tolim.brainid.oauth;

import cn.tolim.brainid.communal.authentication.core.web.PersistFieldAutoFillHandler;
import cn.tolim.brainid.communal.authentication.core.web.aspect.InjectInstAspect;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import cn.tolim.brainid.communal.security.autoconfigure.SaTokenWebAutoConfiguration;
import cn.tolim.brainid.communal.web.autoconfigure.ApiPathPrefixAutoConfiguration;
import cn.tolim.brainid.communal.web.autoconfigure.MvcSecurityAutoConfiguration;
import cn.tolim.brainid.communal.web.autoconfigure.SwaggerAutoConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = {
        "cn.tolim.brainid.oauth",
        "cn.tolim.brainid.communal.authentication.captcha.endpoint",
        "cn.tolim.brainid.communal.authentication.provider.scancode",
        "cn.tolim.brainid.communal.core.config",
        "cn.tolim.brainid.communal.data",
        "cn.tolim.brainid.communal.protocol"
})
@ConfigurationPropertiesScan("cn.tolim.brainid.oauth")
@ImportAutoConfiguration(exclude = {
        ApiPathPrefixAutoConfiguration.class,
        SaTokenWebAutoConfiguration.class,
        SwaggerAutoConfiguration.class,
        MvcSecurityAutoConfiguration.class
})
@Import({PersistFieldAutoFillHandler.class, InjectInstAspect.class})
@MapperScan(
        basePackages = "cn.tolim.brainid.communal.data",
        markerInterface = IJpaMapper.class,
        sqlSessionTemplateRef = "sqlSessionTemplate")
public class OAuthApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(OAuthApplication.class, args);
    }
}
