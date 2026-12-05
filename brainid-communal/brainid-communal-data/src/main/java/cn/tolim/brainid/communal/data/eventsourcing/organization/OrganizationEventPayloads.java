package cn.tolim.brainid.communal.data.eventsourcing.organization;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.jpa.support.JpaEntityMetadata;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

public final class OrganizationEventPayloads {

    private static final JpaEntityMetadata METADATA = JpaEntityMetadata.of(Organizations.class);

    private OrganizationEventPayloads() {
    }

    // Writing every mapped column keeps the projection independent of the event history.
    public static Map<String, Object> fullState(Organizations organization) {
        Map<String, Object> payload = new LinkedHashMap<>();
        for (JpaEntityMetadata.ColumnMapping column : METADATA.columns()) {
            Object value = column.read(organization);
            if (value != null) {
                payload.put(column.field().getName(), encode(value));
            }
        }
        return payload;
    }

    public static Organizations toEntity(Map<String, Object> payload) {
        Organizations organization = new Organizations();
        for (JpaEntityMetadata.ColumnMapping column : METADATA.columns()) {
            Object value = payload.get(column.field().getName());
            if (value != null) {
                column.write(organization, decode(column.field().getType(), value));
            }
        }
        return organization;
    }

    // Null references keep the stored value, matching the column-skipping update path of the table.
    public static Organizations merge(Organizations existing, Organizations change) {
        Organizations merged = copy(change);
        for (JpaEntityMetadata.ColumnMapping column : METADATA.columns()) {
            if (column.read(merged) == null) {
                column.write(merged, column.read(existing));
            }
        }
        return merged;
    }

    public static Organizations copy(Organizations source) {
        Organizations copy = new Organizations();
        for (JpaEntityMetadata.ColumnMapping column : METADATA.columns()) {
            column.write(copy, column.read(source));
        }
        return copy;
    }

    public static int intValue(Map<String, Object> payload, String field) {
        if (payload.get(field) instanceof Number number) {
            return number.intValue();
        }
        throw new ValidationException("EVENT_PAYLOAD_INVALID",
                "Organization event payload needs an integer " + field);
    }

    private static Object encode(Object value) {
        if (value instanceof Date date) {
            return date.getTime();
        }
        return value;
    }

    private static Object decode(Class<?> type, Object value) {
        if (type == String.class) {
            return value.toString();
        }
        if (type == int.class || type == Integer.class) {
            return ((Number) value).intValue();
        }
        if (type == long.class || type == Long.class) {
            return ((Number) value).longValue();
        }
        if (type == Date.class) {
            return new Date(((Number) value).longValue());
        }
        throw new ValidationException("EVENT_PAYLOAD_INVALID",
                "Organization event payload cannot carry a field of type " + type.getName());
    }
}