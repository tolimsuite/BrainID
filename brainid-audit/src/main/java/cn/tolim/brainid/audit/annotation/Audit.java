package cn.tolim.brainid.audit.annotation;

import cn.tolim.brainid.audit.event.type.EventType;
import java.lang.annotation.*;

@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
public @interface Audit {

  EventType type();

  String content() default "";
}
