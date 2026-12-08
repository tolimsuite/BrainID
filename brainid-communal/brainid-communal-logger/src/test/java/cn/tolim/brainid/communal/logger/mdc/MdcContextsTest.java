package cn.tolim.brainid.communal.logger.mdc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.logger.keys.MdcKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class MdcContextsTest {

    private final RequestContext context = new RequestContext("trace-1", "203.0.113.7", "user-1", "tenant-1");

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void appliesPresentFields() {
        MdcContexts.apply(context);

        assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("trace-1");
        assertThat(MDC.get(MdcKeys.CLIENT_IP)).isEqualTo("203.0.113.7");
        assertThat(MDC.get(MdcKeys.SUBJECT_ID)).isEqualTo("user-1");
        assertThat(MDC.get(MdcKeys.TENANT_ID)).isEqualTo("tenant-1");
    }

    @Test
    void removesAbsentFields() {
        MdcContexts.apply(context);

        MdcContexts.apply(new RequestContext("trace-2", null, null, null));

        assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("trace-2");
        assertThat(MDC.get(MdcKeys.CLIENT_IP)).isNull();
        assertThat(MDC.get(MdcKeys.SUBJECT_ID)).isNull();
        assertThat(MDC.get(MdcKeys.TENANT_ID)).isNull();
    }

    @Test
    void clearRemovesAllKnownKeys() {
        MdcContexts.apply(context);

        MdcContexts.clear();

        assertThat(MDC.get(MdcKeys.TRACE_ID)).isNull();
        assertThat(MDC.get(MdcKeys.CLIENT_IP)).isNull();
        assertThat(MDC.get(MdcKeys.SUBJECT_ID)).isNull();
        assertThat(MDC.get(MdcKeys.TENANT_ID)).isNull();
    }

    @Test
    void traceIdIsEmptyWithoutMdc() {
        assertThat(MdcContexts.traceId()).isEmpty();
    }

    @Test
    void traceIdReflectsBoundContext() {
        MdcContexts.apply(context);

        assertThat(MdcContexts.traceId()).contains("trace-1");
    }

    @Test
    void openAppliesUntilClosed() {
        try (MdcScope scope = MdcContexts.open(context)) {
            assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("trace-1");
        }

        assertThat(MDC.get(MdcKeys.TRACE_ID)).isNull();
    }

    @Test
    void nestedScopesRestoreOuterContext() {
        MDC.put(MdcKeys.TRACE_ID, "outermost");

        try (MdcScope outer = MdcContexts.open(context)) {
            try (MdcScope inner = MdcContexts.open(new RequestContext("trace-2", null, null, null))) {
                assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("trace-2");
                assertThat(MDC.get(MdcKeys.CLIENT_IP)).isNull();
                assertThat(MDC.get(MdcKeys.SUBJECT_ID)).isNull();
            }

            assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("trace-1");
            assertThat(MDC.get(MdcKeys.CLIENT_IP)).isEqualTo("203.0.113.7");
            assertThat(MDC.get(MdcKeys.SUBJECT_ID)).isEqualTo("user-1");
        }

        assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("outermost");
        assertThat(MDC.get(MdcKeys.CLIENT_IP)).isNull();
    }

    @Test
    void runRestoresPreviousValues() {
        MDC.put(MdcKeys.TRACE_ID, "previous");

        MdcContexts.run(context, () -> assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("trace-1"));

        assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("previous");
    }

    @Test
    void runRestoresPreviousValuesWhenActionThrows() {
        MDC.put(MdcKeys.TRACE_ID, "previous");
        MDC.put(MdcKeys.TENANT_ID, "previous-tenant");
        AtomicReference<String> seenTraceId = new AtomicReference<>();

        assertThatThrownBy(() -> MdcContexts.run(context, () -> {
            seenTraceId.set(MDC.get(MdcKeys.TRACE_ID));
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class).hasMessage("boom");

        assertThat(seenTraceId.get()).isEqualTo("trace-1");
        assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("previous");
        assertThat(MDC.get(MdcKeys.TENANT_ID)).isEqualTo("previous-tenant");
    }

    @Test
    void callReturnsValueAndRestores() throws Exception {
        String traceId = MdcContexts.call(context, () -> MDC.get(MdcKeys.TRACE_ID));

        assertThat(traceId).isEqualTo("trace-1");
        assertThat(MDC.get(MdcKeys.TRACE_ID)).isNull();
    }

    @Test
    void callRestoresPreviousValuesWhenActionThrows() {
        MDC.put(MdcKeys.SUBJECT_ID, "previous-subject");

        assertThatThrownBy(() -> MdcContexts.call(context, () -> {
            throw new IOException("boom");
        })).isInstanceOf(IOException.class).hasMessage("boom");

        assertThat(MDC.get(MdcKeys.SUBJECT_ID)).isEqualTo("previous-subject");
        assertThat(MDC.get(MdcKeys.TRACE_ID)).isNull();
    }

    @Test
    void keepsMdcIsolatedAcrossThreads() throws Exception {
        RequestContext second = new RequestContext("trace-2", null, null, null);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var firstTrace = executor.submit(() -> MdcContexts.call(context, () -> MDC.get(MdcKeys.TRACE_ID)));
            var secondTrace = executor.submit(() -> MdcContexts.call(second, () -> MDC.get(MdcKeys.TRACE_ID)));

            assertThat(firstTrace.get()).isEqualTo("trace-1");
            assertThat(secondTrace.get()).isEqualTo("trace-2");
        }
    }

    @Test
    void wrapPropagatesMdcToAnotherThread() throws Exception {
        MDC.put(MdcKeys.TRACE_ID, "trace-1");

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var result = executor.submit(MdcContexts.wrap(() -> MDC.get(MdcKeys.TRACE_ID)));

            assertThat(result.get()).isEqualTo("trace-1");
        }
    }

    @Test
    void wrapRestoresCallerValuesWhenTaskThrows() {
        MDC.put(MdcKeys.TRACE_ID, "captured");
        Runnable task = () -> {
            throw new IllegalStateException("boom");
        };
        Runnable wrapped = MdcContexts.wrap(task);
        MDC.put(MdcKeys.TRACE_ID, "caller");

        assertThatThrownBy(wrapped::run).isInstanceOf(IllegalStateException.class).hasMessage("boom");

        assertThat(MDC.get(MdcKeys.TRACE_ID)).isEqualTo("caller");
    }

    @Test
    void wrapClearsKeysMissingFromCapturedContext() {
        AtomicReference<String> seenTenantId = new AtomicReference<>();
        Runnable wrapped = MdcContexts.wrap(() -> seenTenantId.set(MDC.get(MdcKeys.TENANT_ID)));
        MDC.put(MdcKeys.TENANT_ID, "caller-tenant");

        wrapped.run();

        assertThat(seenTenantId.get()).isNull();
        assertThat(MDC.get(MdcKeys.TENANT_ID)).isEqualTo("caller-tenant");
    }

    @Test
    void decorateCapturesMdcForSubmittedTasks() {
        MDC.put(MdcKeys.TRACE_ID, "trace-1");
        Executor executor = MdcContexts.decorate(Runnable::run);
        AtomicReference<String> seen = new AtomicReference<>();

        executor.execute(() -> seen.set(MDC.get(MdcKeys.TRACE_ID)));

        assertThat(seen.get()).isEqualTo("trace-1");
    }
}