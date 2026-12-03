package cn.tolim.brainid.communal.data.jpa.spring;

import org.springframework.context.ApplicationContext;

public final class MybatisJpaContext {

    private static ApplicationContext context;

    private MybatisJpaContext() {
    }

    public static void init(ApplicationContext applicationContext) {
        if (applicationContext == null) {
            throw new IllegalArgumentException("applicationContext must not be null");
        }
        context = applicationContext;
    }

    public static Object getBean(String id) {
        return requireContext().getBean(id);
    }

    public static <T> T getBean(Class<T> requiredType) {
        return requireContext().getBean(requiredType);
    }

    public static <T> T getBean(String name, Class<T> requiredType) {
        return requireContext().getBean(name, requiredType);
    }

    public static ApplicationContext getApplicationContext() {
        return requireContext();
    }

    private static ApplicationContext requireContext() {
        if (context == null) {
            throw new IllegalStateException("MybatisJpaContext has not been initialized");
        }
        return context;
    }
}
