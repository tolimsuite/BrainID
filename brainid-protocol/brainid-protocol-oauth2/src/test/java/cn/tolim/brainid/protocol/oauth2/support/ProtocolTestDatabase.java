package cn.tolim.brainid.protocol.oauth2.support;

import java.nio.file.Path;

import cn.tolim.brainid.communal.test.db.TestPostgres;

final class ProtocolTestDatabase {

    private static TestPostgres postgres;

    static synchronized TestPostgres instance() {
        if (postgres == null) {
            TestPostgres started = new TestPostgres();
            try {
                started.migrate(Path.of(System.getProperty("brainid.db.dir")));
            } catch (Exception e) {
                started.close();
                throw new IllegalStateException("cannot migrate the protocol test database", e);
            }
            postgres = started;
        }
        return postgres;
    }

    private ProtocolTestDatabase() {
    }
}