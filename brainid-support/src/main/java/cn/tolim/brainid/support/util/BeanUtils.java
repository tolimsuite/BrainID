package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.i18n.Messages;
import com.google.common.collect.Maps;
import java.beans.PropertyDescriptor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.FatalBeanException;
import org.springframework.cglib.beans.BeanMap;
import org.springframework.util.Assert;
import org.springframework.util.ClassUtils;

public class BeanUtils extends org.springframework.beans.BeanUtils {

  public static <T> Map<String, Object> beanToMap(T bean) {
    Map<String, Object> map = Maps.newHashMap();
    if (bean != null) {
      BeanMap beanMap = BeanMap.create(bean);
      for (Object key : beanMap.keySet()) {
        map.put(key.toString(), beanMap.get(key));
      }
    }
    return map;
  }

  public static <T> T mapToBean(Map<String, Object> map, Class<T> clazz) {
    T bean;
    try {
      bean = clazz.getDeclaredConstructor().newInstance();
    } catch (InstantiationException
        | InvocationTargetException
        | NoSuchMethodException
        | IllegalAccessException e) {
      throw new RuntimeException(e);
    }
    BeanMap beanMap = BeanMap.create(bean);
    beanMap.putAll(map);
    return bean;
  }

  public static void merge(Object source, Object target) throws BeansException {
    merge(source, target, null, (String[]) null);
  }

  public static void merge(Object source, Object target, @Nullable String... ignoreProperties)
      throws BeansException {
    merge(source, target, null, ignoreProperties);
  }

  public static void merge(
      Object source,
      Object target,
      @Nullable Class<?> editable,
      @Nullable String... ignoreProperties)
      throws BeansException {

    Assert.notNull(source, "Source must not be null");
    Assert.notNull(target, "Target must not be null");

    Class<?> actualEditable = target.getClass();

    if (Objects.nonNull(editable)) {
      if (!editable.isInstance(target)) {
        throw new IllegalArgumentException(
            Messages.get(
                "error.support.bean.target_not_editable",
                target.getClass().getName(),
                editable.getName()));
      }
      actualEditable = editable;
    }

    PropertyDescriptor[] targetPds = getPropertyDescriptors(actualEditable);
    List<String> ignoreList =
        (Objects.nonNull(ignoreProperties) ? Arrays.asList(ignoreProperties) : null);
    boolean check;
    for (PropertyDescriptor targetPd : targetPds) {
      Method writeMethod = targetPd.getWriteMethod();
      check =
          Objects.nonNull(writeMethod)
              && (Objects.isNull(ignoreList) || !ignoreList.contains(targetPd.getName()));
      if (check) {
        PropertyDescriptor sourcePd = getPropertyDescriptor(source.getClass(), targetPd.getName());
        if (sourcePd != null) {
          Method readMethod = sourcePd.getReadMethod();
          if (Objects.nonNull(readMethod)
              && ClassUtils.isAssignable(
                  writeMethod.getParameterTypes()[0], readMethod.getReturnType())) {
            try {
              if (!Modifier.isPublic(readMethod.getDeclaringClass().getModifiers())) {
                readMethod.setAccessible(true);
              }
              Object value = readMethod.invoke(source);
              if (!Modifier.isPublic(writeMethod.getDeclaringClass().getModifiers())) {
                writeMethod.setAccessible(true);
              }
              if (Objects.nonNull(value)) {
                writeMethod.invoke(target, value);
              }
            } catch (Throwable ex) {
              throw new FatalBeanException(
                  Messages.get("error.support.bean.copy_property_failed", targetPd.getName()), ex);
            }
          }
        }
      }
    }
  }
}
