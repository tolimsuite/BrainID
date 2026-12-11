package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.i18n.Messages;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class ReflectionUtils {

  public static Class<?> getSuperClassGenricType(Class<?> clazz, int index) {
    Type genType = clazz.getGenericSuperclass();

    if (!(genType instanceof ParameterizedType)) {
      log.warn(
          Messages.get(
              "log.support.reflection.superclass_not_parameterized", clazz.getSimpleName()));
      return Object.class;
    }

    Type[] params = ((ParameterizedType) genType).getActualTypeArguments();

    if (index >= params.length || index < 0) {
      log.warn(
          Messages.get(
              "log.support.reflection.index_out_of_range",
              index,
              clazz.getSimpleName(),
              params.length));
      return Object.class;
    }

    if (!(params[index] instanceof Class)) {
      log.warn(
          Messages.get(
              "log.support.reflection.generic_parameter_not_class", clazz.getSimpleName()));
      return Object.class;
    }

    return (Class<?>) params[index];
  }

  @SuppressWarnings("unchecked")
  public static <T> Class<T> getSuperGenericType(Class<?> clazz) {
    return (Class<T>) getSuperClassGenricType(clazz, 0);
  }

  public static List<Field> getAllFields(Class<?> clazz) {
    Field[] fields = clazz.getDeclaredFields();
    List<Field> result = new LinkedList<>(Arrays.asList(fields));
    Class<?> superClass = clazz.getSuperclass();
    if (superClass.equals(Object.class)) {
      return result;
    }

    List<Field> superAllFields = getAllFields(superClass);

    for (Field i : result) {
      superAllFields =
          superAllFields.stream()
              .filter(j -> !i.getName().equals(j.getName()))
              .collect(Collectors.toList());
    }
    result.addAll(superAllFields);
    return result;
  }
}
