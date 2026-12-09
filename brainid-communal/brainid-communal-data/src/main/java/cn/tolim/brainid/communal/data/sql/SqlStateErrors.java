package cn.tolim.brainid.communal.data.sql;

import java.sql.SQLException;

public final class SqlStateErrors {

    private static final String UNIQUE_VIOLATION = "23505";
    private static final String FOREIGN_KEY_VIOLATION = "23503";

    private SqlStateErrors() {
    }

    public static boolean isUniqueViolation(Throwable error) {
        return matches(error, UNIQUE_VIOLATION);
    }

    public static boolean isForeignKeyViolation(Throwable error) {
        return matches(error, FOREIGN_KEY_VIOLATION);
    }

    private static boolean matches(Throwable error, String sqlState) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException && sqlState.equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}