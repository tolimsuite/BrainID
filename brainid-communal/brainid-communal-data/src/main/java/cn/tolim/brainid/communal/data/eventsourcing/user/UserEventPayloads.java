package cn.tolim.brainid.communal.data.eventsourcing.user;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.support.JpaEntityMetadata;

import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class UserEventPayloads {

    public static final String EMAIL_VERIFIED = "emailVerified";

    public static final String MOBILE_VERIFIED = "mobileVerified";

    public static final String PASSWORD = "password";

    public static final String DECIPHERABLE = "decipherable";

    public static final String PASSWORD_SET_TYPE = "passwordSetType";

    public static final String PASSWORD_LAST_SET_TIME = "passwordLastSetTime";

    private static final JpaEntityMetadata METADATA = JpaEntityMetadata.of(UserInfo.class);

    private UserEventPayloads() {
    }

    // Writing every mapped column keeps the projection independent of the event history.
    public static Map<String, Object> fullState(UserInfo user, boolean includeCredentials) {
        Map<String, Object> payload = new LinkedHashMap<>();
        for (JpaEntityMetadata.ColumnMapping column : METADATA.columns()) {
            String name = column.field().getName();
            if (!includeCredentials && (PASSWORD.equals(name) || DECIPHERABLE.equals(name))) {
                continue;
            }
            Object value = column.read(user);
            if (value != null) {
                payload.put(name, encode(value));
            }
        }
        payload.put(EMAIL_VERIFIED, user.getEmailVerified());
        payload.put(MOBILE_VERIFIED, user.getMobileVerified());
        return payload;
    }

    public static UserInfo toEntity(Map<String, Object> payload) {
        UserInfo user = new UserInfo();
        for (JpaEntityMetadata.ColumnMapping column : METADATA.columns()) {
            Object value = payload.get(column.field().getName());
            if (value != null) {
                column.write(user, decode(column.field().getType(), value));
            }
        }
        user.setEmailVerified(intValue(payload, EMAIL_VERIFIED));
        user.setMobileVerified(intValue(payload, MOBILE_VERIFIED));
        return user;
    }

    // Null references keep the stored value, matching the column-skipping update path of the table.
    public static UserInfo merge(UserInfo existing, UserInfo change) {
        UserInfo merged = copy(change);
        for (JpaEntityMetadata.ColumnMapping column : METADATA.columns()) {
            if (column.read(merged) == null) {
                column.write(merged, column.read(existing));
            }
        }
        // Verification survives a partial update; only a changed contact value resets it.
        if (Objects.equals(merged.getEmail(), existing.getEmail())) {
            merged.setEmailVerified(existing.getEmailVerified());
        }
        if (Objects.equals(merged.getMobile(), existing.getMobile())) {
            merged.setMobileVerified(existing.getMobileVerified());
        }
        return merged;
    }

    public static UserInfo copy(UserInfo source) {
        UserInfo copy = new UserInfo();
        for (JpaEntityMetadata.ColumnMapping column : METADATA.columns()) {
            column.write(copy, column.read(source));
        }
        copy.setEmailVerified(source.getEmailVerified());
        copy.setMobileVerified(source.getMobileVerified());
        return copy;
    }

    public static int intValue(Map<String, Object> payload, String field) {
        if (payload.get(field) instanceof Number number) {
            return number.intValue();
        }
        throw new ValidationException("EVENT_PAYLOAD_INVALID",
                "User event payload needs an integer " + field);
    }

    public static long longValue(Map<String, Object> payload, String field) {
        if (payload.get(field) instanceof Number number) {
            return number.longValue();
        }
        throw new ValidationException("EVENT_PAYLOAD_INVALID",
                "User event payload needs a number " + field);
    }

    public static String stringValue(Map<String, Object> payload, String field) {
        if (payload.get(field) instanceof String value) {
            return value;
        }
        throw new ValidationException("EVENT_PAYLOAD_INVALID",
                "User event payload needs text " + field);
    }

    private static Object encode(Object value) {
        if (value instanceof Date date) {
            return date.getTime();
        }
        if (value instanceof byte[] bytes) {
            return Base64.getEncoder().encodeToString(bytes);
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
        if (type == byte[].class) {
            return Base64.getDecoder().decode(value.toString());
        }
        throw new ValidationException("EVENT_PAYLOAD_INVALID",
                "User event payload cannot carry a field of type " + type.getName());
    }
}