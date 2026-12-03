package cn.tolim.brainid.communal.data.jpa.query;

import cn.tolim.brainid.communal.data.jpa.functions.IGetter;

import java.io.Serializable;
import java.lang.invoke.SerializedLambda;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public class LambdaQuery<T> {

    private final List<Condition> conditions = new ArrayList<>();
    private boolean softDelete = true;

    public LambdaQuery<T> eq(IGetter<T> getter, Object value) {
        add(Operator.EQ, getter, value);
        return this;
    }

    public LambdaQuery<T> notEq(IGetter<T> getter, Object value) {
        add(Operator.NOT_EQ, getter, value);
        return this;
    }

    public LambdaQuery<T> like(IGetter<T> getter, Object value) {
        add(Operator.LIKE, getter, value);
        return this;
    }

    public LambdaQuery<T> notNull(IGetter<T> getter) {
        conditions.add(new Condition(Operator.IS_NOT_NULL, propertyName(getter), null, List.of()));
        return this;
    }

    private void add(Operator operator, IGetter<T> getter, Object value) {
        conditions.add(new Condition(operator, propertyName(getter), value, List.of()));
    }

    private String propertyName(IGetter<T> getter) {
        try {
            Method writeReplace = getter.getClass().getDeclaredMethod("writeReplace");
            writeReplace.setAccessible(true);
            SerializedLambda lambda = (SerializedLambda) writeReplace.invoke(getter);
            String methodName = lambda.getImplMethodName();
            if (!methodName.startsWith("get") || methodName.length() <= 3) {
                throw new IllegalArgumentException("getter must be a JavaBean getter: " + methodName);
            }
            return Character.toLowerCase(methodName.charAt(3)) + methodName.substring(4);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to resolve lambda getter", exception);
        }
    }

    public List<Condition> getConditions() {
        return List.copyOf(conditions);
    }

    public boolean isSoftDelete() {
        return softDelete;
    }

    public void setSoftDelete(boolean softDelete) {
        this.softDelete = softDelete;
    }
}
