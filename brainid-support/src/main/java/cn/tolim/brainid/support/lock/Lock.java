package cn.tolim.brainid.support.lock;

import java.lang.annotation.*;
import java.util.concurrent.TimeUnit;

@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Lock {

  String namespaces() default "";

  long time() default 1800;

  TimeUnit unit() default TimeUnit.SECONDS;

  String spEL() default "";

  boolean throwException() default true;
}
