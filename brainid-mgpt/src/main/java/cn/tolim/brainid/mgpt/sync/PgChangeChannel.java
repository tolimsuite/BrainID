package cn.tolim.brainid.mgpt.sync;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// the PostgreSQL driver is runtime-scoped for the applications, so the LISTEN API is reached reflectively
final class PgChangeChannel implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(PgChangeChannel.class);

    static final String CHANNEL = "brainid_changes";

    private static final Class<?> PG_CONNECTION_TYPE = pgConnectionType();

    private static final Method GET_NOTIFICATIONS = notificationsMethod();

    private static final Method GET_PAYLOAD = payloadMethod();

    private final Connection connection;

    private final Object pgConnection;

    private PgChangeChannel(Connection connection, Object pgConnection) {
        this.connection = connection;
        this.pgConnection = pgConnection;
    }

    static PgChangeChannel open(DataSource dataSource) throws SQLException {
        Connection connection = dataSource.getConnection();
        try {
            connection.setAutoCommit(true);
            try (Statement statement = connection.createStatement()) {
                statement.execute("LISTEN " + CHANNEL);
            }
            LOGGER.info("Change data capture channel is listening, channel={}", CHANNEL);
            return new PgChangeChannel(connection, connection.unwrap(PG_CONNECTION_TYPE));
        } catch (SQLException | RuntimeException exception) {
            releaseOnFailure(connection, exception);
            throw exception;
        }
    }

    List<String> poll(int timeoutMillis) throws SQLException {
        Object[] notifications = notifications(timeoutMillis);
        List<String> payloads = new ArrayList<>(notifications.length);
        for (Object notification : notifications) {
            payloads.add(payload(notification));
        }
        return payloads;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }

    private Object[] notifications(int timeoutMillis) throws SQLException {
        try {
            return (Object[]) GET_NOTIFICATIONS.invoke(pgConnection, timeoutMillis);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof SQLException sqlException) {
                throw sqlException;
            }
            throw new IllegalStateException(
                    "PostgreSQL change notification poll failed", cause);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(
                    "PostgreSQL change notification API is not accessible", exception);
        }
    }

    private static String payload(Object notification) {
        try {
            return (String) GET_PAYLOAD.invoke(notification);
        } catch (InvocationTargetException exception) {
            throw new IllegalStateException(
                    "PostgreSQL change notification payload is unreadable", exception.getCause());
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(
                    "PostgreSQL change notification payload API is not accessible", exception);
        }
    }

    private static void releaseOnFailure(Connection connection, Exception failure) {
        try {
            connection.close();
        } catch (SQLException closeFailure) {
            failure.addSuppressed(closeFailure);
        }
    }

    private static Class<?> pgConnectionType() {
        try {
            return Class.forName("org.postgresql.PGConnection");
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(
                    "Change data capture requires the PostgreSQL JDBC driver", exception);
        }
    }

    private static Method notificationsMethod() {
        try {
            return PG_CONNECTION_TYPE.getMethod("getNotifications", int.class);
        } catch (NoSuchMethodException exception) {
            throw new IllegalStateException(
                    "The PostgreSQL driver does not expose getNotifications", exception);
        }
    }

    private static Method payloadMethod() {
        Class<?> notificationType = GET_NOTIFICATIONS.getReturnType().getComponentType();
        try {
            return notificationType.getMethod("getParameter");
        } catch (NoSuchMethodException exception) {
            throw new IllegalStateException(
                    "The PostgreSQL driver does not expose the notification payload", exception);
        }
    }
}