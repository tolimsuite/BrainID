package cn.tolim.brainid.communal.context.scope;

import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.trace.TraceIds;

public final class RequestContexts {

    private static final ScopedValue<RequestContext> CURRENT = ScopedValue.newInstance();

    public static RequestContext start(String clientIp) {
        return new RequestContext(TraceIds.newTraceId(), clientIp, null, null);
    }

    public static Optional<RequestContext> current() {
        return CURRENT.isBound() ? Optional.of(CURRENT.get()) : Optional.empty();
    }

    public static RequestContext require() {
        if (!CURRENT.isBound()) {
            throw new IllegalStateException("request context is not bound to the current scope");
        }
        return CURRENT.get();
    }

    public static void run(RequestContext context, Runnable action) {
        ScopedValue.where(CURRENT, context).run(action);
    }

    public static <T> T call(RequestContext context, Callable<T> action) throws Exception {
        return ScopedValue.where(CURRENT, context).call(action::call);
    }

    public static Runnable wrap(Runnable task) {
        RequestContext context = require();
        return () -> ScopedValue.where(CURRENT, context).run(task);
    }

    public static <T> Callable<T> wrap(Callable<T> task) {
        RequestContext context = require();
        return () -> ScopedValue.where(CURRENT, context).call(task::call);
    }

    public static Executor decorate(Executor executor) {
        return task -> executor.execute(wrap(task));
    }

    private RequestContexts() {
    }
}