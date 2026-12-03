package cn.tolim.brainid.communal.data.common.support;

import java.sql.*;

public class JdbcUtils {

    public static Connection connect(String url, String user, String pwd, String driverClass) {
        try {
            Class.forName(driverClass);
            return java.sql.DriverManager.getConnection(url, user, pwd);
        } catch (ClassNotFoundException | SQLException e) {
            throw new IllegalStateException("Failed to connect to database " + url, e);
        }
    }

    public static void release(Connection conn, Statement stmt, ResultSet rs) {
        close(rs, "result set");
        close(stmt, "statement");
        close(conn, "connection");
    }

    public static void release(
            Connection conn, Statement stmt, PreparedStatement pstmt, ResultSet rs) {
        close(rs, "result set");
        close(stmt, "statement");
        close(pstmt, "prepared statement");
        close(conn, "connection");
    }

    private static void close(AutoCloseable closeable, String resourceName) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Exception e) {
                throw new IllegalStateException("Failed to close JDBC " + resourceName, e);
            }
        }
    }

    public void release(Connection conn) {
        if (conn != null) {
            try {
                conn.close();
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to close database connection", e);
            }
        }
    }
}
