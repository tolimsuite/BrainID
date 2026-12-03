package cn.tolim.brainid.platform.sdk.servlet;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class BrainIdPermissionRulesTest {

    private final BrainIdPermissionRules rules = BrainIdPermissionRules.builder()
            .rule("GET", "/api/orders", "api:order:read")
            .rule("POST", "/api/orders/*/refund", "api:order:refund")
            .rule("GET", "/api/admin/**", "api:admin:read")
            .build();

    @Test
    void exactPathAndMethodMatch() {
        assertThat(rules.permissionCode(request("GET", "/api/orders")))
                .isEqualTo("api:order:read");
    }

    @Test
    void wildcardSegmentMatches() {
        assertThat(rules.permissionCode(request("POST", "/api/orders/42/refund")))
                .isEqualTo("api:order:refund");
    }

    @Test
    void recursiveWildcardMatchesNestedPaths() {
        assertThat(rules.permissionCode(request("GET", "/api/admin/users/roles")))
                .isEqualTo("api:admin:read");
    }

    @Test
    void methodMismatchDoesNotMatch() {
        assertThat(rules.permissionCode(request("DELETE", "/api/orders")))
                .isNull();
    }

    @Test
    void unknownPathDoesNotMatch() {
        assertThat(rules.permissionCode(request("GET", "/api/other")))
                .isNull();
    }

    @Test
    void contextPathIsIgnoredForMatching() {
        MockHttpServletRequest request = request("GET", "/app/api/orders");
        request.setContextPath("/app");

        assertThat(rules.permissionCode(request)).isEqualTo("api:order:read");
    }

    @Test
    void firstMatchingRuleWins() {
        BrainIdPermissionRules ordered = BrainIdPermissionRules.builder()
                .rule("*", "/api/**", "api:fallback")
                .rule("GET", "/api/orders", "api:order:read")
                .build();

        assertThat(ordered.permissionCode(request("GET", "/api/orders")))
                .isEqualTo("api:fallback");
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        return request;
    }
}
