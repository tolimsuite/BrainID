package cn.tolim.brainid.core.tenant.datasource.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.sql.DataSource;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.datasource.routing.RoutingDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TenantDataSourcesTest {

    private final Connection defaultConnection = mock(Connection.class);
    private final Connection acmeConnection = mock(Connection.class);
    private final Connection otherConnection = mock(Connection.class);

    private DataSource defaultDataSource;
    private DataSource acmeDataSource;
    private DataSource otherTenantDataSource;

    @BeforeEach
    void createDataSources() throws SQLException {
        defaultDataSource = dataSourceReturning(defaultConnection);
        acmeDataSource = dataSourceReturning(acmeConnection);
        otherTenantDataSource = dataSourceReturning(otherConnection);
    }

    @Test
    void routesToTenantDataSourceWithinTenantContext() throws Exception {
        RoutingDataSource dataSource = TenantDataSources.create(defaultDataSource, Map.of("acme", acmeDataSource));
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme");

        Connection connection = RequestContexts.call(context, dataSource::getConnection);

        assertThat(connection).isSameAs(acmeConnection);
    }

    @Test
    void normalizesMixedCaseAndWhitespaceTenantKeysToTheSameRoute() throws Exception {
        RoutingDataSource dataSource = TenantDataSources.create(defaultDataSource, Map.of(" ACME ", acmeDataSource));
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "Acme");

        Connection connection = RequestContexts.call(context, dataSource::getConnection);

        assertThat(connection).isSameAs(acmeConnection);
    }

    @Test
    void usesDefaultDataSourceWithoutRequestContext() throws SQLException {
        RoutingDataSource dataSource = TenantDataSources.create(defaultDataSource, Map.of("acme", acmeDataSource));

        assertThat(dataSource.getConnection()).isSameAs(defaultConnection);
    }

    @Test
    void usesDefaultDataSourceWhenContextHasNoTenant() throws Exception {
        RoutingDataSource dataSource = TenantDataSources.create(defaultDataSource, Map.of("acme", acmeDataSource));
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", null);

        Connection connection = RequestContexts.call(context, dataSource::getConnection);

        assertThat(connection).isSameAs(defaultConnection);
    }

    @Test
    void usesDefaultDataSourceForUnknownTenant() throws Exception {
        RoutingDataSource dataSource = TenantDataSources.create(defaultDataSource, Map.of("acme", acmeDataSource));
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "globex");

        Connection connection = RequestContexts.call(context, dataSource::getConnection);

        assertThat(connection).isSameAs(defaultConnection);
    }

    @Test
    void resolvesRouteForEveryConnectionAcquisition() throws Exception {
        RoutingDataSource dataSource = TenantDataSources.create(defaultDataSource, Map.of("acme", acmeDataSource));
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme");

        Connection tenantConnection = RequestContexts.call(context, dataSource::getConnection);
        Connection fallbackConnection = dataSource.getConnection();

        assertThat(tenantConnection).isSameAs(acmeConnection);
        assertThat(fallbackConnection).isSameAs(defaultConnection);
        verify(acmeDataSource, times(1)).getConnection();
        verify(defaultDataSource, times(1)).getConnection();
    }

    @Test
    void rejectsInvalidTenantContextWhenAcquiringConnection() {
        RoutingDataSource dataSource = TenantDataSources.create(defaultDataSource, Map.of("acme", acmeDataSource));
        RequestContext context = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme corp");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> RequestContexts.call(context, dataSource::getConnection))
                .withMessage("tenant code must match [a-z][a-z0-9_-]{1,63} but was acme corp");
    }

    @Test
    void rejectsNullDefaultDataSource() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantDataSources.create(null, Map.of("acme", acmeDataSource)))
                .withMessage("defaultDataSource must not be null");
    }

    @Test
    void rejectsNullTenantDataSourceMap() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantDataSources.create(defaultDataSource, null))
                .withMessage("tenantDataSources must not be null");
    }

    @Test
    void rejectsNullTenantKey() {
        Map<String, DataSource> tenantDataSources = new HashMap<>();
        tenantDataSources.put(null, acmeDataSource);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantDataSources.create(defaultDataSource, tenantDataSources))
                .withMessage("tenantDataSources must not contain a null tenant code");
    }

    @Test
    void rejectsNullDataSourceForTenant() {
        Map<String, DataSource> tenantDataSources = new HashMap<>();
        tenantDataSources.put("acme", null);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantDataSources.create(defaultDataSource, tenantDataSources))
                .withMessage("tenantDataSources must not contain a null data source for tenant 'acme'");
    }

    @Test
    void rejectsInvalidTenantKey() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantDataSources.create(defaultDataSource, Map.of("acme corp", acmeDataSource)))
                .withMessage("tenant code must match [a-z][a-z0-9_-]{1,63} but was acme corp");
    }

    @Test
    void rejectsTenantKeysThatNormalizeToTheSameRoute() {
        Map<String, DataSource> tenantDataSources = new LinkedHashMap<>();
        tenantDataSources.put("acme", acmeDataSource);
        tenantDataSources.put("ACME", otherTenantDataSource);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantDataSources.create(defaultDataSource, tenantDataSources))
                .withMessage("tenantDataSources must not contain duplicate tenant code 'acme'");
    }

    private static DataSource dataSourceReturning(Connection connection) throws SQLException {
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(connection);
        return dataSource;
    }
}