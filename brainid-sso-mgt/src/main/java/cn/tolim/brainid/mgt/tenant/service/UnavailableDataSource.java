package cn.tolim.brainid.mgt.tenant.service;

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.logging.Logger;

import javax.sql.DataSource;

final class UnavailableDataSource implements DataSource {

    static final UnavailableDataSource INSTANCE = new UnavailableDataSource();

    private UnavailableDataSource() {
    }

    private static SQLException unavailable() {
        return new SQLException("the tenant data source is configured but is not ready for routing");
    }

    @Override
    public Connection getConnection() throws SQLException {
        throw unavailable();
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        throw unavailable();
    }

    @Override
    public PrintWriter getLogWriter() {
        return null;
    }

    @Override
    public void setLogWriter(PrintWriter out) {
    }

    @Override
    public void setLoginTimeout(int seconds) {
    }

    @Override
    public int getLoginTimeout() {
        return 0;
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        throw new SQLFeatureNotSupportedException("no parent logger");
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        throw new SQLException("not a wrapper");
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) {
        return false;
    }
}