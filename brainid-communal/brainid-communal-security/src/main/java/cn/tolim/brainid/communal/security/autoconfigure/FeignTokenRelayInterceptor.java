package cn.tolim.brainid.communal.security.autoconfigure;

import cn.dev33.satoken.stp.StpUtil;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class FeignTokenRelayInterceptor {

    public void apply(Object requestTemplate) {
        try {
            Method header = requestTemplate.getClass().getMethod("header", String.class, String[].class);
            header.invoke(requestTemplate, StpUtil.getTokenName(), new String[]{StpUtil.getTokenValue()});
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException exception) {
            throw new IllegalStateException("Unable to relay the Sa-Token header to Feign", exception);
        }
    }
}
