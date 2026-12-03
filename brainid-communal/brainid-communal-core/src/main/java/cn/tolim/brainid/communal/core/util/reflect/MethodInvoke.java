package cn.tolim.brainid.communal.core.util.reflect;

import java.lang.reflect.Method;


public class MethodInvoke {

    public MethodInvoke() {
    }

    public static Object invokeMethod(Object bean, String methodName,
                                      Object[] args) throws Exception {
        Class<? extends Object> beanClass = bean.getClass();
        Class<?>[] argsClass = new Class[args.length];
        for (int i = 0, j = args.length; i < j; i++) {
            argsClass[i] = args[i].getClass();
        }

        Method method = beanClass.getMethod(methodName, argsClass);
        return method.invoke(bean, args);
    }

    public static Object invokeMethod(Object bean, String methodName)
            throws Exception {
        Class<? extends Object> beanClass = bean.getClass();
        Method method = beanClass.getMethod(methodName);
        return method.invoke(bean, new Object[]{});
    }

    public static Object invokeStaticMethod(Class<?> beanClass, String methodName,
                                            Object[] args) throws Exception {
        Class<?>[] argsClass = new Class[args.length];
        for (int i = 0, j = args.length; i < j; i++) {
            argsClass[i] = args[i].getClass();
        }

        Method method = beanClass.getMethod(methodName, argsClass);
        return method.invoke(null, args);
    }

    public static Object invokeStaticMethod(Class<?> beanClass, String methodName)
            throws Exception {
        Method method = beanClass.getMethod(methodName);
        return method.invoke(null, new Object[]{});
    }

}
