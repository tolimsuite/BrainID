package cn.tolim.brainid.mgpt;

import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import cn.tolim.brainid.communal.authentication.core.web.PersistFieldAutoFillHandler;
import cn.tolim.brainid.communal.authentication.core.web.aspect.InjectInstAspect;
import cn.tolim.brainid.communal.security.autoconfigure.SaTokenWebAutoConfiguration;
import cn.tolim.brainid.communal.web.autoconfigure.MvcSecurityAutoConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.Import;

@SpringBootApplication(exclude = {MvcSecurityAutoConfiguration.class,
        SaTokenWebAutoConfiguration.class}, scanBasePackages = {
        "cn.tolim.brainid.mgpt",
        "cn.tolim.brainid.communal.authentication.captcha.endpoint",
        "cn.tolim.brainid.communal.authentication.provider.scancode",
        "cn.tolim.brainid.communal.core.config",
        "cn.tolim.brainid.communal.data",
        "cn.tolim.brainid.communal.synchronizer"
})
@Import({PersistFieldAutoFillHandler.class, InjectInstAspect.class})
@ConfigurationPropertiesScan("cn.tolim.brainid.mgpt")
@MapperScan(
        basePackages = "cn.tolim.brainid.communal.data",
        markerInterface = IJpaMapper.class,
        sqlSessionTemplateRef = "sqlSessionTemplate")
public class MGPTApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(MGPTApplication.class, args);
    }
}
