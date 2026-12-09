package cn.tolim.brainid.support.util;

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
      log.warn(clazz.getSimpleName() + "'s superclass not ParameterizedType");
      return Object.class;
    }

    Type[] params = ((ParameterizedType) genType).getActualTypeArguments();

    if (index >= params.length || index < 0) {
      log.warn(
          "Index: "
              + index
              + ", Size of "
              + clazz.getSimpleName()
              + "'s Parameterized Type: "
              + params.length);
      return Object.class;
    }

    if (!(params[index] instanceof Class)) {
      log.warn(clazz.getSimpleName() + " not set the actual class on superclass generic parameter");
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
