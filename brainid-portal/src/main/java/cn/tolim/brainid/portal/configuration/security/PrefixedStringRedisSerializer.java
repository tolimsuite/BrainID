package cn.tolim.brainid.portal.configuration.security;

import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

public class PrefixedStringRedisSerializer implements RedisSerializer<String> {

  private final StringRedisSerializer delegate = StringRedisSerializer.UTF_8;
  private final String prefix;

  public PrefixedStringRedisSerializer(String prefix) {
    this.prefix = prefix + ":";
  }

  @Override
  public byte[] serialize(@Nullable String value) {
    return value == null ? null : delegate.serialize(prefix + value);
  }

  @Override
  public String deserialize(@Nullable byte[] bytes) {
    if (bytes == null) {
      return null;
    }
    String value = delegate.deserialize(bytes);
    return value == null ? null : value.substring(prefix.length());
  }

  @Override
  public boolean canSerialize(Class<?> type) {
    return delegate.canSerialize(type);
  }
}
