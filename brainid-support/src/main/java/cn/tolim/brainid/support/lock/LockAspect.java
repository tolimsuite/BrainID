package cn.tolim.brainid.support.lock;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.crypto.CryptoFacade;
import cn.tolim.brainid.support.util.SpelUtils;
import java.time.Duration;
import java.util.Arrays;
import tools.jackson.databind.json.JsonMapper;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class LockAspect {

  private static final Duration DEFAULT_LEASE = Duration.ofSeconds(30);

  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  private final RedisLock redisLock;

  public LockAspect(RedisLock redisLock) {
    this.redisLock = redisLock;
  }

  public static String getBrainIdLockKeyPrefix() {
    return ApplicationContextHelp.getBean(CacheProperties.class).getRedis().getKeyPrefix()
        + COLON
        + "lock"
        + COLON
        + "keys";
  }

  static String defaultSuffix(MethodSignature signature, Object[] args) {
    String arguments;
    try {
      arguments = MAPPER.writeValueAsString(args);
    } catch (Exception e) {
      arguments = Arrays.toString(args);
    }
    return CryptoFacade.sha256Hex(
        signature.getDeclaringTypeName() + "#" + signature.getName() + arguments);
  }

  @Around(value = "@annotation(lock)", argNames = "pjp,lock")
  public Object around(ProceedingJoinPoint pjp, Lock lock) throws Throwable {
    Object[] args = pjp.getArgs();
    MethodSignature signature = (MethodSignature) pjp.getSignature();
    String suffix;
    if (!StringUtils.isBlank(lock.spEL())) {
      suffix = SpelUtils.parser(pjp.getTarget(), lock.spEL(), signature.getMethod(), args);
    } else {
      suffix = defaultSuffix(signature, args);
    }
    String namespaces =
        StringUtils.isNotBlank(lock.namespaces()) ? lock.namespaces() + BrainIdConstants.COLON : "";
    String key = getBrainIdLockKeyPrefix() + namespaces + suffix;
    Duration lease =
        lock.time() > 0 ? Duration.of(lock.time(), lock.unit().toChronoUnit()) : DEFAULT_LEASE;
    String token = redisLock.tryLock(key, lease);
    if (token != null) {
      try {
        return pjp.proceed();
      } finally {
        redisLock.unlock(key, token);
      }
    }
    if (!lock.throwException()) {
      return null;
    }
    throw new BrainIdLockException();
  }
}
