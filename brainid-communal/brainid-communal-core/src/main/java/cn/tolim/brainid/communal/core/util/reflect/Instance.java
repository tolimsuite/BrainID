package cn.tolim.brainid.communal.core.util.reflect;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Constructor;

public class Instance {

    private static final Logger _logger = LoggerFactory.getLogger(Instance.class);

    public Instance() {
    }


    public static Object newInstance(String className) {
        Class<?> cls;
        try {
            cls = Class.forName(className);
            Constructor<?> constructor = cls.getConstructor();
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            _logger.error("Failed to instantiate class {}", className, e);
            throw new IllegalStateException("Failed to instantiate class " + className, e);
        }
    }

    public static Object newInstance(Class<?> cls) {
        try {
            Constructor<?> constructor = cls.getConstructor();
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            _logger.error("Failed to instantiate class {}", cls.getName(), e);
            throw new IllegalStateException("Failed to instantiate class " + cls.getName(), e);
        }
    }

    public static Object newInstance(String className, Object[] args) {
        Class<?> newClass;
        try {
            newClass = Class.forName(className);
            Class<?>[] argsClass = new Class[args.length];

            for (int i = 0, j = args.length; i < j; i++) {
                argsClass[i] = args[i].getClass();
            }

            Constructor<?> cons = newClass.getConstructor(argsClass);
            return cons.newInstance(args);
        } catch (ReflectiveOperationException e) {
            _logger.error("Failed to instantiate class {} with {} arguments", className, args.length, e);
            throw new IllegalStateException("Failed to instantiate class " + className + " with " + args.length + " arguments", e);
        }
    }

    public static <T> Object newInstance(Class<T> cls, Object[] args) {
        try {
            Class<?>[] argsClass = new Class[args.length];

            for (int i = 0, j = args.length; i < j; i++) {
                argsClass[i] = args[i].getClass();
            }

            Constructor<T> cons = cls.getConstructor(argsClass);
            return cons.newInstance(args);
        } catch (ReflectiveOperationException e) {
            _logger.error("Failed to instantiate class {} with {} arguments", cls.getName(), args.length, e);
            throw new IllegalStateException("Failed to instantiate class " + cls.getName() + " with " + args.length + " arguments", e);
        }
    }
}
