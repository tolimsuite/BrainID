package cn.tolim.brainid.communal.data.governance;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SodViolationDetectorTest {

    private static final SodRule PAYMENTS_AUDIT_RULE = new SodRule("rule-1", "inst-1",
            "Payments versus audit", "role-pay", "role-audit", SodSeverity.HIGH, 1, "admin-1",
            Instant.parse("2026-01-01T00:00:00Z"));

    @Test
    void aUserHoldingBothEffectiveRolesIsReported() {
        List<EffectiveRoleHolder> holders = List.of(
                new EffectiveRoleHolder("user-1", "sara", "Sara",
                        Set.of("role-pay", "role-audit")));

        List<SodViolation> violations = SodViolationDetector.detect(
                List.of(PAYMENTS_AUDIT_RULE), holders);

        assertThat(violations).containsExactly(new SodViolation("rule-1",
                "Payments versus audit", SodSeverity.HIGH, "user-1", "sara", "Sara",
                "role-pay", "role-audit"));
    }

    @Test
    void aUserHoldingOnlyOneOfTheRolesIsNotReported() {
        List<EffectiveRoleHolder> holders = List.of(
                new EffectiveRoleHolder("user-1", "sara", "Sara", Set.of("role-pay")),
                new EffectiveRoleHolder("user-2", "bob", "Bob", Set.of("role-audit")));

        assertThat(SodViolationDetector.detect(List.of(PAYMENTS_AUDIT_RULE), holders)).isEmpty();
    }

    @Test
    void disabledRulesAreSkippedEvenWhenBothRolesAreHeld() {
        SodRule disabled = new SodRule("rule-2", "inst-1", "Paused split", "role-pay",
                "role-audit", SodSeverity.CRITICAL, 0, "admin-1",
                Instant.parse("2026-01-01T00:00:00Z"));
        List<EffectiveRoleHolder> holders = List.of(
                new EffectiveRoleHolder("user-1", "sara", "Sara",
                        Set.of("role-pay", "role-audit")));

        assertThat(SodViolationDetector.detect(List.of(disabled), holders)).isEmpty();
    }

    @Test
    void oneHolderCanViolateSeveralRules() {
        SodRule other = new SodRule("rule-2", "inst-1", "Payments versus reporting",
                "role-pay", "role-report", SodSeverity.MEDIUM, 1, "admin-1",
                Instant.parse("2026-01-01T00:00:00Z"));
        List<EffectiveRoleHolder> holders = List.of(
                new EffectiveRoleHolder("user-1", "sara", "Sara",
                        Set.of("role-pay", "role-audit", "role-report")));

        assertThat(SodViolationDetector.detect(List.of(PAYMENTS_AUDIT_RULE, other), holders))
                .extracting(SodViolation::ruleId)
                .containsExactly("rule-1", "rule-2");
    }
}