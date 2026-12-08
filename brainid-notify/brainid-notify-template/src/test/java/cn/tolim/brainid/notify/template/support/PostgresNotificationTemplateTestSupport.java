package cn.tolim.brainid.notify.template.support;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.notify.core.template.LocalizedTemplateStore;
import cn.tolim.brainid.notify.template.persistence.MybatisLocalizedTemplateStore;
import cn.tolim.brainid.notify.template.persistence.NotificationTemplateMapper;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

public abstract class PostgresNotificationTemplateTestSupport {

    private static final long NODE_ID = 7;

    private static TestPostgres postgres;
    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    protected SqlSession session;
    protected LocalizedTemplateStore store;

    @BeforeAll
    static void startDatabase() throws Exception {
        if (postgres != null) {
            return;
        }
        // one container per test JVM; the Testcontainers reaper stops it when the JVM exits
        postgres = new TestPostgres();
        postgres.migrate(Path.of(System.getProperty("brainid.db.dir")));
        dataSource = new PooledDataSource(
                "org.postgresql.Driver", postgres.jdbcUrl(), postgres.username(), postgres.password());
        sqlSessionFactory = buildSqlSessionFactory();
    }

    @BeforeEach
    void openSession() throws SQLException {
        clearTable();
        session = sqlSessionFactory.openSession(true);
        store = new MybatisLocalizedTemplateStore(session.getMapper(NotificationTemplateMapper.class));
    }

    @AfterEach
    void closeSession() {
        session.close();
    }

    protected void insertTemplate(long id, String code, String locale, String subject, String body)
            throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "insert into brainid_notification_templates"
                             + " (id, code, locale, subject, body, version, created_at, updated_at)"
                             + " values (?, ?, ?, ?, ?, 0, now(), now())")) {
            statement.setLong(1, id);
            statement.setString(2, code);
            statement.setString(3, locale);
            if (subject == null) {
                statement.setNull(4, Types.VARCHAR);
            } else {
                statement.setString(4, subject);
            }
            statement.setString(5, body);
            statement.executeUpdate();
        }
    }

    private static void clearTable() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_notification_templates");
        }
    }

    private static SqlSessionFactory buildSqlSessionFactory() throws Exception {
        GlobalConfig globalConfig = new GlobalConfig()
                .setBanner(false)
                .setDbConfig(new GlobalConfig.DbConfig())
                .setIdentifierGenerator(new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)))
                .setMetaObjectHandler(new AuditFieldHandler());

        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setConfiguration(new MybatisConfiguration());
        factoryBean.setGlobalConfig(globalConfig);
        factoryBean.setTransactionFactory(new JdbcTransactionFactory());

        SqlSessionFactory factory = factoryBean.getObject();
        factory.getConfiguration().addMapper(NotificationTemplateMapper.class);
        return factory;
    }
}