package cn.tolim.brainid.communal.data.config;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.permission.RequestContextTenantLineHandler;
import cn.tolim.brainid.communal.data.sql.SqlLoggingInterceptor;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DataProperties.class)
public class DataConfiguration {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(DataProperties properties) {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        if (properties.permission().enabled()) {
            interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(
                    new RequestContextTenantLineHandler(properties.permission().tenantTables())));
        }
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.POSTGRE_SQL));
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }

    @Bean
    @ConditionalOnProperty(prefix = "brainid.data", name = "sql-logging", havingValue = "true")
    public SqlLoggingInterceptor sqlLoggingInterceptor() {
        return new SqlLoggingInterceptor();
    }

    @Bean
    public IdentifierGenerator identifierGenerator(DataProperties properties) {
        return new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(properties.nodeId()));
    }

    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new AuditFieldHandler();
    }
}