package cn.tolim.brainid.communal.logger.mdc;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.logger.keys.MdcKeys;
import org.slf4j.MDC;

public final class MdcContexts {

    public static void apply(RequestContext context) {
        putOrRemove(MdcKeys.TRACE_ID, context.traceId());
        putOrRemove(MdcKeys.CLIENT_IP, context.clientIp());
        putOrRemove(MdcKeys.SUBJECT_ID, context.subjectId());
        putOrRemove(MdcKeys.TENANT_ID, context.tenantId());
    }

    public static void clear() {
        MDC.remove(MdcKeys.TRACE_ID);
        MDC.remove(MdcKeys.CLIENT_IP);
        MDC.remove(MdcKeys.SUBJECT_ID);
        MDC.remove(MdcKeys.TENANT_ID);
    }

    public static Optional<String> traceId() {
        return Optional.ofNullable(MDC.get(MdcKeys.TRACE_ID));
    }

    public static MdcScope open(RequestContext context) {
        Map<String, String> previous = snapshot();
        apply(context);
        return new MdcScope(previous);
    }

    public static void run(RequestContext context, Runnable action) {
        try (MdcScope scope = open(context)) {
            action.run();
        }
    }

    public static <T> T call(RequestContext context, Callable<T> action) throws Exception {
        try (MdcScope scope = open(context)) {
            return action.call();
        }
    }

    public static Runnable wrap(Runnable task) {
        Map<String, String> captured = snapshot();
        return () -> {
            Map<String, String> previous = snapshot();
            restore(captured);
            try {
                task.run();
            } finally {
                restore(previous);
            }
        };
    }

    public static <T> Callable<T> wrap(Callable<T> task) {
        Map<String, String> captured = snapshot();
        return () -> {
            Map<String, String> previous = snapshot();
            restore(captured);
            try {
                return task.call();
            } finally {
                restore(previous);
            }
        };
    }

    public static Executor decorate(Executor executor) {
        return task -> executor.execute(wrap(task));
    }

    private static void putOrRemove(String key, String value) {
        if (value == null) {
            MDC.remove(key);
        } else {
            MDC.put(key, value);
        }
    }

    private static Map<String, String> snapshot() {
        Map<String, String> values = new HashMap<>();
        values.put(MdcKeys.TRACE_ID, MDC.get(MdcKeys.TRACE_ID));
        values.put(MdcKeys.CLIENT_IP, MDC.get(MdcKeys.CLIENT_IP));
        values.put(MdcKeys.SUBJECT_ID, MDC.get(MdcKeys.SUBJECT_ID));
        values.put(MdcKeys.TENANT_ID, MDC.get(MdcKeys.TENANT_ID));
        return values;
    }

    static void restore(Map<String, String> values) {
        values.forEach(MdcContexts::putOrRemove);
    }

    private MdcContexts() {
    }
}