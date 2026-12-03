package cn.tolim.brainid.communal.idempotent.contract;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    String key() default "";

    long timeout() default 300L;

    String message() default "请勿重复提交";

    IdempotentType type() default IdempotentType.REQUEST;
}
