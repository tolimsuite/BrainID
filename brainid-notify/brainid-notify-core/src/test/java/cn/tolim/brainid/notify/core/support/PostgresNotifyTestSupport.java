package cn.tolim.brainid.notify.core.support;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.notify.core.persistence.MybatisNotificationDeliveryRepository;
import cn.tolim.brainid.notify.core.persistence.MybatisNotificationRepository;
import cn.tolim.brainid.notify.core.persistence.NotificationDeliveryMapper;
import cn.tolim.brainid.notify.core.persistence.NotificationMapper;
import cn.tolim.brainid.notify.core.repository.NotificationDeliveryRepository;
import cn.tolim.brainid.notify.core.repository.NotificationRepository;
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

public abstract class PostgresNotifyTestSupport {

    private static final long NODE_ID = 7;

    private static TestPostgres postgres;
    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    protected SqlSession session;
    protected NotificationRepository notificationRepository;
    protected NotificationDeliveryRepository deliveryRepository;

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
        clearTables();
        session = sqlSessionFactory.openSession(true);
        notificationRepository = new MybatisNotificationRepository(session.getMapper(NotificationMapper.class));
        deliveryRepository =
                new MybatisNotificationDeliveryRepository(session.getMapper(NotificationDeliveryMapper.class));
    }

    @AfterEach
    void closeSession() {
        session.close();
    }

    private static void clearTables() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_notification_deliveries, brainid_notifications");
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
        factory.getConfiguration().addMapper(NotificationMapper.class);
        factory.getConfiguration().addMapper(NotificationDeliveryMapper.class);
        return factory;
    }
}