package cn.tolim.brainid.openapi;

import cn.tolim.brainid.communal.authentication.core.web.PersistFieldAutoFillHandler;
import cn.tolim.brainid.communal.authentication.core.web.aspect.InjectInstAspect;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import cn.tolim.brainid.communal.identity.scim.ScimGroupController;
import cn.tolim.brainid.communal.identity.scim.ScimGroupService;
import cn.tolim.brainid.communal.identity.scim.ScimOrganizationController;
import cn.tolim.brainid.communal.identity.scim.ScimOrganizationService;
import cn.tolim.brainid.communal.identity.scim.ScimServiceProviderConfigController;
import cn.tolim.brainid.communal.identity.scim.ScimUserController;
import cn.tolim.brainid.communal.identity.scim.ScimUserService;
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
        "cn.tolim.brainid.openapi",
        "cn.tolim.brainid.communal.core.config",
        "cn.tolim.brainid.communal.data"
})
@ConfigurationPropertiesScan("cn.tolim.brainid.openapi")
@Import({PersistFieldAutoFillHandler.class, InjectInstAspect.class,
        ScimUserController.class, ScimGroupController.class,
        ScimOrganizationController.class, ScimServiceProviderConfigController.class,
        ScimUserService.class, ScimGroupService.class, ScimOrganizationService.class})
@MapperScan(
        basePackages = "cn.tolim.brainid.communal.data",
        markerInterface = IJpaMapper.class,
        sqlSessionTemplateRef = "sqlSessionTemplate")
public class OpenApiApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(OpenApiApplication.class, args);
    }
}