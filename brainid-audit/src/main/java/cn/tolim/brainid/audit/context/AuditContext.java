package cn.tolim.brainid.audit.context;

import cn.tolim.brainid.audit.entity.Target;
import com.alibaba.ttl.TransmittableThreadLocal;
import com.google.common.collect.Lists;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.util.CollectionUtils;

public class AuditContext {

  private static final TransmittableThreadLocal<String> CONTENT = new TransmittableThreadLocal<>();

  private static final TransmittableThreadLocal<Authentication> AUTHENTICATION =
      new TransmittableThreadLocal<>();

  private static final TransmittableThreadLocal<List<Target>> TARGET_LIST =
      new TransmittableThreadLocal<>();

  private static final TransmittableThreadLocal<Map<String, Object>> ADDITIONAL_DATA =
      new TransmittableThreadLocal<>();

  public static String getContent() {
    return CONTENT.get();
  }

  public static void setContent(String content) {
    CONTENT.set(content);
  }

  public static void removeContent() {
    CONTENT.remove();
  }

  public static Object getAdditionalData(String key) {
    return getAdditionalData().get(key);
  }

  public static Map<String, Object> getAdditionalData() {
    Map<String, Object> values = ADDITIONAL_DATA.get();
    if (CollectionUtils.isEmpty(values)) {
      ADDITIONAL_DATA.set(new HashMap<>(16));
    }
    return values;
  }

  public static void putAdditionalData(String key, Object value) {
    Map<String, Object> values = ADDITIONAL_DATA.get();
    if (CollectionUtils.isEmpty(values)) {
      HashMap<String, Object> map = new HashMap<>(16);
      map.put(key, value);
      ADDITIONAL_DATA.set(map);
      return;
    }
    values.put(key, value);
  }

  public static void putAdditionalData(Map<String, Object> value) {
    ADDITIONAL_DATA.set(value);
  }

  public static Authentication getAuthorization() {
    return AUTHENTICATION.get();
  }

  public static void setAuthorization(Authentication authorization) {
    AUTHENTICATION.set(authorization);
  }

  public static List<Target> getTarget() {
    return TARGET_LIST.get();
  }

  public static void setTarget(Target... target) {
    if (!Objects.isNull(target)) {
      TARGET_LIST.set(Lists.newArrayList(target));
    }
  }

  public static void setTarget(List<Target> targets) {
    if (!CollectionUtils.isEmpty(targets)) {
      TARGET_LIST.set(targets);
    }
  }

  public static void addTarget(Target target) {
    if (!Objects.isNull(target)) {
      List<Target> targetList = getTarget();
      if (Objects.isNull(targetList)) {
        targetList = new ArrayList<>();
      }
      targetList.add(target);
      TARGET_LIST.set(targetList);
    }
  }

  public static void removeTarget() {
    TARGET_LIST.remove();
  }

  public static void removeAuthentication() {
    AUTHENTICATION.remove();
  }

  public static void removeAdditionalData() {
    ADDITIONAL_DATA.remove();
  }

  public static void removeAdditionalData(String key) {
    Map<String, Object> values = ADDITIONAL_DATA.get();
    if (!CollectionUtils.isEmpty(values)) {
      values.remove(key);
    }
  }

  public static void removeAuditContext() {
    removeAdditionalData();
    removeContent();
    removeTarget();
    removeAuthentication();
  }
}
