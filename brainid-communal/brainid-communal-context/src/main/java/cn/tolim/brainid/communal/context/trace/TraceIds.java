package cn.tolim.brainid.communal.context.trace;

import java.util.regex.Pattern;

import cn.tolim.brainid.communal.core.id.Uuids;

public final class TraceIds {

    private static final Pattern TRACE_ID_PATTERN = Pattern.compile("[0-9a-f]{32}");

    public static String newTraceId() {
        return Uuids.v7Hex();
    }

    public static String newParentId() {
        return Uuids.v7Hex().substring(16);
    }

    public static boolean isValid(String traceId) {
        return traceId != null
                && TRACE_ID_PATTERN.matcher(traceId).matches()
                && !traceId.chars().allMatch(value -> value == '0');
    }

    private TraceIds() {
    }
}