package cn.tolim.brainid.communal.data.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.data.sql.SqlLoggingInterceptor;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

class DataConfigurationTest {

    @Test
    void disablesSqlLoggingAndTenantFilterByDefault() {
        try (AnnotationConfigApplicationContext context = context(Map.of())) {
            assertThat(context.getBeansOfType(SqlLoggingInterceptor.class)).isEmpty();
            assertThat(innerInterceptors(context))
                    .hasSize(2)
                    .noneMatch(TenantLineInnerInterceptor.class::isInstance);
        }
    }

    @Test
    void registersSqlLoggingInterceptorWhenEnabled() {
        try (AnnotationConfigApplicationContext context = context(Map.of("brainid.data.sql-logging", "true"))) {
            assertThat(context.getBeansOfType(SqlLoggingInterceptor.class)).hasSize(1);
        }
    }

    @Test
    void registersTenantFilterBeforePaginationWhenEnabled() {
        try (AnnotationConfigApplicationContext context = context(Map.of(
                "brainid.data.permission.enabled", "true",
                "brainid.data.permission.tenant-tables[0]", "brainid_accounts"))) {
            assertThat(innerInterceptors(context))
                    .hasSize(3)
                    .first()
                    .isInstanceOf(TenantLineInnerInterceptor.class);
        }
    }

    private static AnnotationConfigApplicationContext context(Map<String, Object> properties) {
        Map<String, Object> values = new HashMap<>(properties);
        values.put("brainid.data.node-id", "7");
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test-properties", values));
        context.register(DataConfiguration.class);
        context.refresh();
        return context;
    }

    private static List<InnerInterceptor> innerInterceptors(AnnotationConfigApplicationContext context) {
        return context.getBean(MybatisPlusInterceptor.class).getInterceptors();
    }
}