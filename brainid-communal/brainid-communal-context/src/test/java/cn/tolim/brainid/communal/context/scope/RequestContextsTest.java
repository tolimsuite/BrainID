package cn.tolim.brainid.communal.context.scope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import cn.tolim.brainid.communal.context.request.RequestContext;
import org.junit.jupiter.api.Test;

class RequestContextsTest {

    @Test
    void currentIsEmptyWhenUnbound() {
        assertThat(RequestContexts.current()).isEmpty();
    }

    @Test
    void requireFailsWhenUnbound() {
        assertThatIllegalStateException()
                .isThrownBy(RequestContexts::require)
                .withMessage("request context is not bound to the current scope");
    }

    @Test
    void startCreatesContextWithGeneratedTraceId() {
        RequestContext context = RequestContexts.start("203.0.113.7");

        assertThat(context.traceId()).matches("[0-9a-f]{32}");
        assertThat(context.clientIp()).isEqualTo("203.0.113.7");
        assertThat(context.subjectId()).isNull();
        assertThat(context.tenantId()).isNull();
    }

    @Test
    void bindsWithinScopeAndClearsAfterwards() {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        RequestContexts.run(context, () -> assertThat(RequestContexts.require()).isEqualTo(context));

        assertThat(RequestContexts.current()).isEmpty();
    }

    @Test
    void callReturnsValue() throws Exception {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        String traceId = RequestContexts.call(context, () -> RequestContexts.require().traceId());

        assertThat(traceId).isEqualTo("trace-1");
    }

    @Test
    void restoresOuterContextAfterNestedScope() {
        RequestContext outer = new RequestContext("outer", null, null, null);
        RequestContext inner = new RequestContext("inner", null, null, null);

        RequestContexts.run(outer, () -> {
            assertThat(RequestContexts.require().traceId()).isEqualTo("outer");

            RequestContexts.run(inner, () -> assertThat(RequestContexts.require().traceId()).isEqualTo("inner"));

            assertThat(RequestContexts.require().traceId()).isEqualTo("outer");
        });
    }

    @Test
    void keepsContextsIsolatedAcrossThreads() throws Exception {
        RequestContext first = new RequestContext("trace-a", null, null, null);
        RequestContext second = new RequestContext("trace-b", null, null, null);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> firstTrace = executor.submit(
                    () -> RequestContexts.call(first, () -> RequestContexts.require().traceId()));
            Future<String> secondTrace = executor.submit(
                    () -> RequestContexts.call(second, () -> RequestContexts.require().traceId()));

            assertThat(firstTrace.get()).isEqualTo("trace-a");
            assertThat(secondTrace.get()).isEqualTo("trace-b");
        }
    }

    @Test
    void wrapPropagatesContextToAnotherThread() throws Exception {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> result = RequestContexts.call(context,
                    () -> executor.submit(RequestContexts.wrap(() -> RequestContexts.require().traceId())));

            assertThat(result.get()).isEqualTo("trace-1");
        }
    }

    @Test
    void decorateCapturesContextForSubmittedTasks() {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        RequestContexts.run(context, () -> {
            Executor executor = RequestContexts.decorate(Runnable::run);

            executor.execute(() -> assertThat(RequestContexts.require().traceId()).isEqualTo("trace-1"));
        });
    }

    @Test
    void startAllowsMissingClientIp() {
        RequestContext context = RequestContexts.start(null);

        assertThat(context.clientIp()).isNull();
        assertThat(context.traceId()).matches("[0-9a-f]{32}");
    }

    @Test
    void runClearsScopeWhenActionThrows() {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        assertThatThrownBy(() -> RequestContexts.run(context, () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class).hasMessage("boom");

        assertThat(RequestContexts.current()).isEmpty();
    }

    @Test
    void callClearsScopeWhenActionThrows() {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        assertThatThrownBy(() -> RequestContexts.call(context, () -> {
            throw new Exception("boom");
        })).isInstanceOf(Exception.class).hasMessage("boom");

        assertThat(RequestContexts.current()).isEmpty();
    }

    @Test
    void restoresOuterScopeWhenNestedScopeThrows() {
        RequestContext outer = new RequestContext("outer", null, null, null);
        RequestContext inner = new RequestContext("inner", null, null, null);

        RequestContexts.run(outer, () -> {
            assertThatThrownBy(() -> RequestContexts.run(inner, () -> {
                throw new IllegalStateException("boom");
            })).isInstanceOf(IllegalStateException.class);

            assertThat(RequestContexts.require().traceId()).isEqualTo("outer");
        });

        assertThat(RequestContexts.current()).isEmpty();
    }

    @Test
    void wrapFailsWhenNoContextIsBound() {
        assertThatIllegalStateException()
                .isThrownBy(() -> RequestContexts.wrap(() -> { }))
                .withMessage("request context is not bound to the current scope");
    }

    @Test
    void decorateFailsWhenSubmittedWithoutContext() {
        Executor executor = RequestContexts.decorate(Runnable::run);

        assertThatIllegalStateException()
                .isThrownBy(() -> executor.execute(() -> { }))
                .withMessage("request context is not bound to the current scope");
    }

    @Test
    void wrapCallableReturnsValueWithCapturedContext() throws Exception {
        RequestContext context = new RequestContext("trace-1", null, null, null);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> result = RequestContexts.call(context, () -> {
                Callable<String> wrapped = RequestContexts.wrap(() -> RequestContexts.require().traceId());
                return executor.submit(wrapped);
            });

            assertThat(result.get()).isEqualTo("trace-1");
        }
    }
}