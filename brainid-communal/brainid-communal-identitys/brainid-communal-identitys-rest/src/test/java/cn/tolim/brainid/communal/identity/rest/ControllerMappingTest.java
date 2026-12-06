package cn.tolim.brainid.communal.identity.rest;

import cn.tolim.brainid.communal.identity.rest.organization.OrganizationController;
import cn.tolim.brainid.communal.identity.rest.resource.ResourceController;
import cn.tolim.brainid.communal.identity.rest.user.UserInfoController;
import cn.tolim.brainid.communal.identity.rest.user.UserPasswordController;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

class ControllerMappingTest {

    @Test
    void keepsPublicPathsAndDistinctControllerNames() {
        assertThat(UserInfoController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/open/idm/Users");
        assertThat(UserPasswordController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/open/idm/Users");
        assertThat(OrganizationController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/open/idm/Organization");
        assertThat(ResourceController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/open/idm/Resources");

        assertThat(UserInfoController.class.getAnnotation(RestController.class).value())
                .isEqualTo("identityUserInfoController");
        assertThat(OrganizationController.class.getAnnotation(RestController.class).value())
                .isEqualTo("identityOrganizationController");
        assertThat(ResourceController.class.getAnnotation(RestController.class).value())
                .isEqualTo("identityResourceController");
    }
}
