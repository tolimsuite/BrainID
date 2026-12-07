package cn.tolim.brainid;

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
        "cn.tolim.brainid.accounts",
        "cn.tolim.brainid.config",
        "cn.tolim.brainid.devicetrust",
        "cn.tolim.brainid.directory",
        "cn.tolim.brainid.federation",
        "cn.tolim.brainid.forwardauth",
        "cn.tolim.brainid.identityproof",
        "cn.tolim.brainid.impersonation",
        "cn.tolim.brainid.interactive",
        "cn.tolim.brainid.kerberos",
        "cn.tolim.brainid.lifecycle",
        "cn.tolim.brainid.oauth",
        "cn.tolim.brainid.passwordless",
        "cn.tolim.brainid.protocol",
        "cn.tolim.brainid.radius",
        "cn.tolim.brainid.security",
        "cn.tolim.brainid.sessionapi",
        "cn.tolim.brainid.support",
        "cn.tolim.brainid.uc",
        "cn.tolim.brainid.wsfed",
        "cn.tolim.brainid.communal.authentication.captcha.endpoint",
        "cn.tolim.brainid.communal.authentication.provider.scancode",
        "cn.tolim.brainid.communal.core.config",
        "cn.tolim.brainid.communal.data",
        "cn.tolim.brainid.communal.protocol"
})
@ConfigurationPropertiesScan({
        "cn.tolim.brainid.accounts",
        "cn.tolim.brainid.config",
        "cn.tolim.brainid.devicetrust",
        "cn.tolim.brainid.directory",
        "cn.tolim.brainid.federation",
        "cn.tolim.brainid.forwardauth",
        "cn.tolim.brainid.identityproof",
        "cn.tolim.brainid.impersonation",
        "cn.tolim.brainid.interactive",
        "cn.tolim.brainid.kerberos",
        "cn.tolim.brainid.lifecycle",
        "cn.tolim.brainid.oauth",
        "cn.tolim.brainid.passwordless",
        "cn.tolim.brainid.protocol",
        "cn.tolim.brainid.radius",
        "cn.tolim.brainid.security",
        "cn.tolim.brainid.sessionapi",
        "cn.tolim.brainid.support",
        "cn.tolim.brainid.uc",
        "cn.tolim.brainid.wsfed"
})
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
public class Application extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
