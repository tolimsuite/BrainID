package cn.tolim.brainid.support.cache;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.util.JsonUtils;
import java.lang.reflect.Method;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.interceptor.KeyGenerator;

public class BrainIdKeyGenerator implements KeyGenerator {

  @Override
  @NonNull
  public Object generate(
      @NonNull Object target, @NonNull Method method, @NonNull Object... params) {
    StringBuilder sb = new StringBuilder();
    sb.append(target.getClass().getName());
    sb.append(method.getName());
    for (Object obj : params) {

      sb.append(JsonUtils.writeValueAsString(obj).hashCode());
    }
    return CryptoFacade.sha256Hex(sb.toString());
  }
}
