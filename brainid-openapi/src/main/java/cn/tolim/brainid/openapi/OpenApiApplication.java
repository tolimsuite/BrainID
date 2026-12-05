package cn.tolim.brainid.openapi;

import cn.tolim.brainid.communal.authentication.core.web.PersistFieldAutoFillHandler;
import cn.tolim.brainid.communal.authentication.core.web.aspect.InjectInstAspect;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import cn.tolim.brainid.communal.identity.rest.organization.OrganizationController;
import cn.tolim.brainid.communal.identity.rest.user.UserInfoController;
import cn.tolim.brainid.communal.identity.scim.ScimGroupController;
import cn.tolim.brainid.communal.identity.scim.ScimOrganizationController;
import cn.tolim.brainid.communal.identity.scim.ScimServiceProviderConfigController;
import cn.tolim.brainid.communal.identity.scim.ScimUserController;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.Import;

@SpringBootApplication(scanBasePackages = {
        "cn.tolim.brainid.openapi",
        "cn.tolim.brainid.communal.core.config",
        "cn.tolim.brainid.communal.data"
})
@ConfigurationPropertiesScan("cn.tolim.brainid.openapi")
@Import({PersistFieldAutoFillHandler.class, InjectInstAspect.class,
        UserInfoController.class, OrganizationController.class,
        ScimUserController.class, ScimGroupController.class,
        ScimOrganizationController.class, ScimServiceProviderConfigController.class})
@MapperScan(
        basePackages = "cn.tolim.brainid.communal.data",
        markerInterface = IJpaMapper.class,
        sqlSessionTemplateRef = "sqlSessionTemplate")
public class OpenApiApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        SpringApplication.run(OpenApiApplication.class, args);
    }
}