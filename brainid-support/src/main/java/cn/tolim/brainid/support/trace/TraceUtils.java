package cn.tolim.brainid.support.trace;

import org.slf4j.MDC;

public class TraceUtils {

  public static void put(String id) {
    MDC.put(TraceAspect.TRACE_ID, id);
  }

  public static String get() {
    return MDC.get(TraceAspect.TRACE_ID);
  }

  public static void remove() {
    MDC.remove(TraceAspect.TRACE_ID);
  }
}
