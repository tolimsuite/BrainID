package cn.tolim.brainid.mgpt.security;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ManagementPathPolicyTest {

    private static final String PREFIX = ApiVersion.PREFIX;

    @Test
    void managementPrefixRequiresACompletePathSegment() {
        assertThat(accessFor(PREFIX + "evil/apps")).isEqualTo(ManagementAccess.NONE);
    }

    @Test
    void managementPrefixWithASeparatorRequiresAdminAccess() {
        assertThat(accessFor(PREFIX + "/apps")).isEqualTo(ManagementAccess.ADMIN);
        assertThat(accessFor(PREFIX)).isEqualTo(ManagementAccess.ADMIN);
    }

    @Test
    void apiDocumentationRequiresAdminAccess() {
        assertThat(accessFor("/v3/api-docs")).isEqualTo(ManagementAccess.ADMIN);
        assertThat(accessFor("/swagger-ui/index.html")).isEqualTo(ManagementAccess.ADMIN);
        assertThat(accessFor("/swagger-ui/v3/api-docs")).isEqualTo(ManagementAccess.ADMIN);
        assertThat(accessFor("/doc.html")).isEqualTo(ManagementAccess.ADMIN);
        assertThat(accessFor("/webjars/swagger-ui/index.js"))
                .isEqualTo(ManagementAccess.ADMIN);
        assertThat(accessFor("/swagger-resources/configuration/ui"))
                .isEqualTo(ManagementAccess.ADMIN);
    }

    @Test
    void onlyHealthActuatorEndpointIsPublic() {
        assertThat(accessFor("/actuator/health")).isEqualTo(ManagementAccess.NONE);
        assertThat(accessFor("/actuator/env")).isEqualTo(ManagementAccess.ADMIN);
    }

    @Test
    void logoutRequiresAuthentication() {
        assertThat(accessFor(PREFIX + "/logout")).isEqualTo(ManagementAccess.AUTHENTICATED);
    }

    @Test
    void disabledMfaEndpointIsReachableSoItCanReturnAnExplicitError() {
        assertThat(accessFor(PREFIX + "/login/mfa")).isEqualTo(ManagementAccess.NONE);
    }

    @Test
    void congressExchangeEndpointIsPublicForUnifiedLogin() {
        assertThat(accessFor(PREFIX + "/login/congress")).isEqualTo(ManagementAccess.NONE);
    }

    @Test
    void captchaEndpointIsPublicForLogin() {
        assertThat(accessFor(PREFIX + "/login/captcha")).isEqualTo(ManagementAccess.NONE);
        assertThat(accessFor(PREFIX + "/captcha")).isEqualTo(ManagementAccess.NONE);
    }

    @Test
    void refreshTokenEndpointIsPublicBecauseTheRefreshTokenIsTheCredential() {
        assertThat(accessFor(PREFIX + "/auth/token/refresh"))
                .isEqualTo(ManagementAccess.NONE);
    }

    private ManagementAccess accessFor(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setContextPath("");
        return ManagementPathPolicy.accessFor(request);
    }
}
