package cn.tolim.brainid.support.web.converter;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.reflect.MethodUtils;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

public class EnumConverterFactory implements ConverterFactory<String, Enum<?>> {

  private static final ConcurrentMap<Class<? extends Enum<?>>, EnumMvcConverterHolder>
      HOLDER_MAPPER = new ConcurrentHashMap<>(16);

  @SuppressWarnings({"unchecked", "rawtypes"})
  @Override
  @NonNull
  public <T extends Enum<?>> Converter<String, T> getConverter(@NonNull Class<T> targetType) {
    EnumMvcConverterHolder holder =
        HOLDER_MAPPER.computeIfAbsent(targetType, EnumMvcConverterHolder::createHolder);
    if (holder.converter != null) {
      return (Converter<String, T>) holder.converter;
    }
    return source -> (T) Enum.valueOf((Class) targetType, source);
  }

  @AllArgsConstructor
  static class EnumMvcConverterHolder {
    @Nullable final EnumMvcConverter<?> converter;

    static EnumMvcConverterHolder createHolder(Class<?> targetType) {
      List<Method> methodList =
          MethodUtils.getMethodsListWithAnnotation(targetType, EnumConvert.class, false, true);
      if (CollectionUtils.isEmpty(methodList)) {
        return new EnumMvcConverterHolder(null);
      }
      Assert.isTrue(
          methodList.size() == 1,
          "@EnumConvertMethod must annotate exactly one static factory method");
      Method method = methodList.get(0);
      Assert.isTrue(
          Modifier.isStatic(method.getModifiers()),
          "@EnumConvertMethod must annotate a static factory method");
      return new EnumMvcConverterHolder(new EnumMvcConverter<>(method));
    }
  }

  static class EnumMvcConverter<T extends Enum<T>> implements Converter<String, T> {

    private final Method method;

    public EnumMvcConverter(Method method) {
      this.method = method;
      this.method.setAccessible(true);
    }

    @Override
    public T convert(String source) {
      if (source.isEmpty()) {

        return null;
      }
      try {

        return (T) method.invoke(null, source);
      } catch (Exception e) {
        throw new IllegalArgumentException(e);
      }
    }
  }
}
