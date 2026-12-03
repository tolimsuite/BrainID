package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSubject;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionItemResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionVersion;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthorizationDecisionTelemetryTest {

    private static final DecisionContext CONTEXT = new DecisionContext(
            "app-1", "inst-1", "u-1", "alice", "Alice", "d-1",
            "session-1", false, true);

    @Test
    void recordsDenyCountReasonAndLatency() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        AuthorizationDecisionTelemetry telemetry =
                new AuthorizationDecisionTelemetry(registry, 0);

        telemetry.record(CONTEXT, result(false), Duration.ofMillis(4));

        assertThat(registry.counter(
                "brainid.authz.pdp.decisions", "mode", "ALL", "result", "deny")
                .count()).isEqualTo(1);
        assertThat(registry.counter(
                "brainid.authz.pdp.decision.reasons", "reason", "NOT_GRANTED")
                .count()).isEqualTo(1);
        assertThat(registry.timer(
                "brainid.authz.pdp.decision.duration", "mode", "ALL", "result", "deny")
                .count()).isEqualTo(1);
    }

    @Test
    void recordsAllowOutcome() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        AuthorizationDecisionTelemetry telemetry =
                new AuthorizationDecisionTelemetry(registry, 1);

        telemetry.record(CONTEXT, result(true), Duration.ofMillis(2));

        assertThat(registry.counter(
                "brainid.authz.pdp.decisions", "mode", "ALL", "result", "allow")
                .count()).isEqualTo(1);
        assertThat(registry.find("brainid.authz.pdp.decision.reasons").counter())
                .isNull();
    }

    @Test
    void sampleRateOutsideRangeIsRejected() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        assertThatThrownBy(() -> new AuthorizationDecisionTelemetry(registry, -0.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AuthorizationDecisionTelemetry(registry, 1.1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static DecisionResult result(boolean allowed) {
        return new DecisionResult(
                allowed,
                DecisionMode.ALL,
                new AuthorizationSubject(
                        "u-1", "alice", "Alice", "d-1", "inst-1", false, true),
                new AuthorizationApplication(
                        "app-1", "Portal", "inst-1",
                        AccessMode.RESTRICTED, DataDefault.NONE, 1),
                List.of(new DecisionItemResult(
                        "api:order:read",
                        allowed,
                        allowed ? List.of() : List.of(DecisionReason.NOT_GRANTED),
                        List.of(),
                        null)),
                new DecisionVersion(12, 3),
                OffsetDateTime.now());
    }
}
