package cn.tolim.brainid.communal.data.risk;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IpRuleServiceTest {

    private final IpRuleStore ipRuleStore = mock(IpRuleStore.class);
    private final IpRuleService ipRuleService = new IpRuleService(ipRuleStore);

    @Test
    void allowsEverythingWithoutRules() {
        when(ipRuleStore.findEnabled("inst-1")).thenReturn(List.of());

        assertThat(ipRuleService.isAllowed("inst-1", "203.0.113.5")).isTrue();
    }

    @Test
    void deniesMatchingDenyRule() {
        when(ipRuleStore.findEnabled("inst-1")).thenReturn(List.of(
                rule("DENY", "203.0.113.0/24")));

        assertThat(ipRuleService.isAllowed("inst-1", "203.0.113.5")).isFalse();
        assertThat(ipRuleService.isAllowed("inst-1", "198.51.100.5")).isTrue();
    }

    @Test
    void denyWinsOverAllow() {
        when(ipRuleStore.findEnabled("inst-1")).thenReturn(List.of(
                rule("ALLOW", "203.0.113.0/24"),
                rule("DENY", "203.0.113.9/32")));

        assertThat(ipRuleService.isAllowed("inst-1", "203.0.113.9")).isFalse();
        assertThat(ipRuleService.isAllowed("inst-1", "203.0.113.10")).isTrue();
    }

    @Test
    void requiresAllowMatchWhenAnAllowListExists() {
        when(ipRuleStore.findEnabled("inst-1")).thenReturn(List.of(
                rule("ALLOW", "10.0.0.0/8")));

        assertThat(ipRuleService.isAllowed("inst-1", "10.1.2.3")).isTrue();
        assertThat(ipRuleService.isAllowed("inst-1", "192.168.1.1")).isFalse();
    }

    @Test
    void deniesUnparsableClientAddressWhenAnAllowListExists() {
        when(ipRuleStore.findEnabled("inst-1")).thenReturn(List.of(
                rule("ALLOW", "10.0.0.0/8")));

        assertThat(ipRuleService.isAllowed("inst-1", "proxy.internal")).isFalse();
    }

    @Test
    void matchesGlobalRulesForAnUnknownInstitution() {
        when(ipRuleStore.findEnabled(null)).thenReturn(List.of(
                rule("DENY", "2001:db8::/32")));

        assertThat(ipRuleService.isAllowed(null, "2001:db8::1")).isFalse();
    }

    private static IpRule rule(String type, String cidr) {
        return new IpRule("rule-" + cidr, "*", type + " " + cidr,
                IpRuleType.valueOf(type), cidr, 1, null, null, null);
    }
}