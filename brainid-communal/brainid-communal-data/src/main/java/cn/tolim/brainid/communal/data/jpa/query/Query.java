package cn.tolim.brainid.communal.data.jpa.query;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Query {

    private final List<Condition> conditions = new ArrayList<>();
    private boolean softDelete = true;

    public static Query builder() {
        return new Query();
    }

    public Query eq(String column, Object value) {
        add(Operator.EQ, column, value);
        return this;
    }

    public Query notEq(String column, Object value) {
        add(Operator.NOT_EQ, column, value);
        return this;
    }

    public Query like(String column, Object value) {
        add(Operator.LIKE, column, value);
        return this;
    }

    public Query gt(String column, Object value) {
        add(Operator.GT, column, value);
        return this;
    }

    public Query ge(String column, Object value) {
        add(Operator.GE, column, value);
        return this;
    }

    public Query lt(String column, Object value) {
        add(Operator.LT, column, value);
        return this;
    }

    public Query le(String column, Object value) {
        add(Operator.LE, column, value);
        return this;
    }

    public Query in(String column, Object... values) {
        conditions.add(new Condition(Operator.IN, column, null, Arrays.asList(values)));
        return this;
    }

    public Query notIn(String column, Object... values) {
        conditions.add(new Condition(Operator.NOT_IN, column, null, Arrays.asList(values)));
        return this;
    }

    public Query isNull(String column) {
        conditions.add(new Condition(Operator.IS_NULL, column, null, List.of()));
        return this;
    }

    public Query notNull(String column) {
        conditions.add(new Condition(Operator.IS_NOT_NULL, column, null, List.of()));
        return this;
    }

    private void add(Operator operator, String column, Object value) {
        if (column == null || column.isBlank()) {
            throw new IllegalArgumentException("column must not be blank");
        }
        conditions.add(new Condition(operator, column, value, List.of()));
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
