package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class AuthorizationDecisionTelemetry {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(AuthorizationDecisionTelemetry.class);

    private final MeterRegistry meterRegistry;
    private final double allowSampleRate;

    public AuthorizationDecisionTelemetry(
            MeterRegistry meterRegistry,
            @Value("${brainid.authz.pdp.audit.allow-sample-rate:0.01}")
            double allowSampleRate) {
        if (allowSampleRate < 0 || allowSampleRate > 1) {
            throw new IllegalArgumentException(
                    "brainid.authz.pdp.audit.allow-sample-rate must be between 0 and 1: "
                            + allowSampleRate);
        }
        this.meterRegistry = meterRegistry;
        this.allowSampleRate = allowSampleRate;
    }

    public void record(
            DecisionContext context,
            DecisionResult result,
            Duration duration) {
        String outcome = result.allowed() ? "allow" : "deny";
        String mode = result.mode().name();
        meterRegistry.counter(
                "brainid.authz.pdp.decisions",
                "mode", mode,
                "result", outcome).increment();
        Timer.builder("brainid.authz.pdp.decision.duration")
                .description("PDP decision latency")
                .tag("mode", mode)
                .tag("result", outcome)
                .register(meterRegistry)
                .record(duration);
        if (!result.allowed()) {
            result.results().stream()
                    .flatMap(item -> item.reasons().stream())
                    .distinct()
                    .forEach(reason -> meterRegistry.counter(
                            "brainid.authz.pdp.decision.reasons",
                            "reason", reason.name()).increment());
        }
        if (!result.allowed() || sampled()) {
            LOGGER.info(
                    "authorization_decision traceId={} outcome={} instId={} appId={} "
                            + "userId={} mode={} reasons={} tenantVersion={} appVersion={} "
                            + "durationMicros={}",
                    MDC.get("traceId"),
                    outcome,
                    context.instId(),
                    context.appId(),
                    context.userId(),
                    mode,
                    reasons(result),
                    result.version().tenant(),
                    result.version().app(),
                    duration.toNanos() / 1_000);
        }
    }

    private boolean sampled() {
        return allowSampleRate > 0
                && ThreadLocalRandom.current().nextDouble() < allowSampleRate;
    }

    private String reasons(DecisionResult result) {
        return result.results().stream()
                .flatMap(item -> item.reasons().stream())
                .map(DecisionReason::name)
                .distinct()
                .sorted()
                .toList()
                .toString();
    }
}
