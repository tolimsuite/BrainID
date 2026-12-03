package cn.tolim.brainid.communal.data.jpa.query;

import java.util.List;

public record Condition(Operator operator, String column, Object value, List<Object> values) {
}
