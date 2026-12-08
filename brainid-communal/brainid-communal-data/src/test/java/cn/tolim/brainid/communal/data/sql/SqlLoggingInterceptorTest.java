package cn.tolim.brainid.communal.data.sql;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.List;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.apache.ibatis.builder.StaticSqlSource;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.cursor.Cursor;
import org.apache.ibatis.executor.BatchResult;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.transaction.Transaction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class SqlLoggingInterceptorTest {

    private static final String PARAMETER_VALUE = "alice@example.com";
    private static final String SQL = "select id from brainid_accounts where username = ? and deleted = false";

    private final Logger logger = (Logger) LoggerFactory.getLogger(SqlLoggingInterceptor.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attachAppender() {
        logger.setLevel(Level.DEBUG);
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.setLevel(null);
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void logsDebugEventWithPlaceholderSqlAndNoParameterValue() throws Throwable {
        RecordingExecutor executor = new RecordingExecutor();

        Object result = new SqlLoggingInterceptor().intercept(queryInvocation(executor));

        assertThat(result).isEqualTo(List.of());
        assertThat(executor.queried).isTrue();
        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.DEBUG);
            assertThat(event.getFormattedMessage())
                    .contains(SQL)
                    .contains("statement=cn.tolim.example.AccountMapper.findByUsername")
                    .doesNotContain(PARAMETER_VALUE);
        });
    }

    @Test
    void skipsLoggingWhenDebugIsDisabled() throws Throwable {
        logger.setLevel(Level.INFO);
        RecordingExecutor executor = new RecordingExecutor();

        Object result = new SqlLoggingInterceptor().intercept(queryInvocation(executor));

        assertThat(result).isEqualTo(List.of());
        assertThat(executor.queried).isTrue();
        assertThat(appender.list).isEmpty();
    }

    private static Invocation queryInvocation(Executor executor) throws NoSuchMethodException {
        Configuration configuration = new Configuration();
        SqlSource sqlSource = new StaticSqlSource(configuration, SQL);
        MappedStatement statement = new MappedStatement.Builder(
                configuration, "cn.tolim.example.AccountMapper.findByUsername", sqlSource, SqlCommandType.SELECT)
                .build();
        Method method = Executor.class.getMethod("query",
                MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class);
        return new Invocation(executor, method, new Object[]{statement, PARAMETER_VALUE, RowBounds.DEFAULT, null});
    }

    private static final class RecordingExecutor implements Executor {

        private boolean queried;

        @Override
        public int update(MappedStatement ms, Object parameter) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <E> List<E> query(MappedStatement ms, Object parameter, RowBounds rowBounds,
                ResultHandler resultHandler, CacheKey cacheKey, BoundSql boundSql) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <E> List<E> query(MappedStatement ms, Object parameter, RowBounds rowBounds,
                ResultHandler resultHandler) {
            queried = true;
            return List.of();
        }

        @Override
        public <E> Cursor<E> queryCursor(MappedStatement ms, Object parameter, RowBounds rowBounds) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<BatchResult> flushStatements() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void commit(boolean required) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void rollback(boolean required) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CacheKey createCacheKey(MappedStatement ms, Object parameterObject, RowBounds rowBounds,
                BoundSql boundSql) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isCached(MappedStatement ms, CacheKey key) {
            return false;
        }

        @Override
        public void clearLocalCache() {
        }

        @Override
        public void deferLoad(MappedStatement ms, MetaObject resultObject, String property, CacheKey key,
                Class<?> targetType) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Transaction getTransaction() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void close(boolean forceRollback) {
        }

        @Override
        public boolean isClosed() {
            return false;
        }

        @Override
        public void setExecutorWrapper(Executor executor) {
            throw new UnsupportedOperationException();
        }
    }
}