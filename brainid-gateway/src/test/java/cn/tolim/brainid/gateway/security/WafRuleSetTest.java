package cn.tolim.brainid.gateway.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WafRuleSetTest {

    private final WafRuleSet rules = new WafRuleSet(properties());

    @Test
    void allowsOrdinaryRequests() {
        WafRuleSet.Verdict verdict = rules.inspect("GET", "/apis/brainid.tolim.cn/v1alpha1/uc/profile",
                "tab=security", "Mozilla/5.0", "https://uc.example.test", 0);

        assertThat(verdict.blocked()).isFalse();
    }

    @Test
    void blocksSqlInjectionAttempts() {
        assertThat(rules.inspect("GET", "/apis/x", "q=1 union select password from users",
                "Mozilla/5.0", null, 0).rule()).isEqualTo("INJECTION_PATTERN");
        assertThat(rules.inspect("GET", "/apis/x", "q=1%20or%201%3D1",
                "Mozilla/5.0", null, 0).rule()).isEqualTo("INJECTION_PATTERN");
    }

    @Test
    void blocksScriptInjectionAttempts() {
        assertThat(rules.inspect("GET", "/apis/x", "next=<script>alert(1)</script>",
                "Mozilla/5.0", null, 0).rule()).isEqualTo("SCRIPT_PATTERN");
        assertThat(rules.inspect("GET", "/apis/x", "url=javascript:alert(1)",
                "Mozilla/5.0", null, 0).rule()).isEqualTo("SCRIPT_PATTERN");
    }

    @Test
    void blocksPathTraversalAndNullBytes() {
        assertThat(rules.inspect("GET", "/apis/../../etc/passwd", null,
                "Mozilla/5.0", null, 0).rule()).isEqualTo("PATH_TRAVERSAL");
        assertThat(rules.inspect("GET", "/apis/x", "file=%2e%2e%2fsecret",
                "Mozilla/5.0", null, 0).rule()).isEqualTo("PATH_TRAVERSAL");
        assertThat(rules.inspect("GET", "/apis/x", "name=alice%00",
                "Mozilla/5.0", null, 0).rule()).isEqualTo("PATH_TRAVERSAL");
    }

    @Test
    void blocksOversizedQueriesAndBodies() {
        assertThat(rules.inspect("GET", "/apis/x", "q=" + "a".repeat(3000),
                "Mozilla/5.0", null, 0).rule()).isEqualTo("QUERY_TOO_LONG");
        assertThat(rules.inspect("POST", "/apis/x", null,
                "Mozilla/5.0", null, 20_000_000).rule()).isEqualTo("BODY_TOO_LARGE");
    }

    @Test
    void blocksScannerUserAgents() {
        assertThat(rules.inspect("GET", "/apis/x", null,
                "sqlmap/1.8", null, 0).rule()).isEqualTo("BLOCKED_USER_AGENT");
    }

    @Test
    void skipsExemptAndPreflightRequests() {
        assertThat(rules.inspect("GET", "/actuator/health?q=union select",
                null, "sqlmap", null, 0).blocked()).isFalse();
        assertThat(rules.inspect("OPTIONS", "/apis/x", "q=1%20or%201%3D1",
                "sqlmap", null, 0).blocked()).isFalse();
    }

    private static WafProperties properties() {
        WafProperties properties = new WafProperties();
        properties.setBlockedUserAgents(List.of("sqlmap", "nikto", "nmap"));
        return properties;
    }
}