package cn.tolim.brainid.communal.datasource.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.communal.datasource.router.DataSourceRouter;

class RoutingDataSourceTest {

    private final Connection primaryConnection = mock(Connection.class);
    private final Connection tenantConnection = mock(Connection.class);
    private final Connection defaultConnection = mock(Connection.class);

    private DataSource primaryDataSource;
    private DataSource tenantDataSource;
    private DataSource defaultTarget;

    @BeforeEach
    void createDataSources() throws SQLException {
        primaryDataSource = dataSourceReturning(primaryConnection);
        tenantDataSource = dataSourceReturning(tenantConnection);
        defaultTarget = dataSourceReturning(defaultConnection);
    }

    @Test
    void routesToTargetDataSourceForCurrentRoute() throws SQLException {
        RoutingDataSource routingDataSource = new RoutingDataSource(
                () -> Optional.of("tenant"),
                Map.of("primary", primaryDataSource, "tenant", tenantDataSource),
                defaultTarget);

        assertThat(routingDataSource.getConnection()).isSameAs(tenantConnection);
    }

    @Test
    void usesDefaultTargetWhenRouteIsEmpty() throws SQLException {
        RoutingDataSource routingDataSource = new RoutingDataSource(
                Optional::empty,
                Map.of("tenant", tenantDataSource),
                defaultTarget);

        assertThat(routingDataSource.getConnection()).isSameAs(defaultConnection);
    }

    @Test
    void usesDefaultTargetWhenRouteIsUnknown() throws SQLException {
        RoutingDataSource routingDataSource = new RoutingDataSource(
                () -> Optional.of("archive"),
                Map.of("tenant", tenantDataSource),
                defaultTarget);

        assertThat(routingDataSource.getConnection()).isSameAs(defaultConnection);
    }

    @Test
    void consultsRouterForEveryConnectionRequest() throws SQLException {
        Deque<Optional<String>> routes = new ArrayDeque<>(List.of(Optional.of("primary"), Optional.of("tenant")));
        AtomicInteger routerInvocations = new AtomicInteger();
        DataSourceRouter router = () -> {
            routerInvocations.incrementAndGet();
            return routes.removeFirst();
        };
        RoutingDataSource routingDataSource = new RoutingDataSource(
                router,
                Map.of("primary", primaryDataSource, "tenant", tenantDataSource),
                defaultTarget);

        assertThat(routingDataSource.getConnection()).isSameAs(primaryConnection);
        assertThat(routingDataSource.getConnection()).isSameAs(tenantConnection);
        assertThat(routerInvocations).hasValue(2);
    }

    @Test
    void rejectsNullRouter() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoutingDataSource(null, Map.of("tenant", tenantDataSource), defaultTarget))
                .withMessage("router must not be null");
    }

    @Test
    void rejectsNullTargetMap() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoutingDataSource(Optional::empty, null, defaultTarget))
                .withMessage("targets must not be null");
    }

    @Test
    void rejectsNullDefaultTarget() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoutingDataSource(Optional::empty, Map.of("tenant", tenantDataSource), null))
                .withMessage("defaultTarget must not be null");
    }

    @Test
    void rejectsNullRoute() {
        Map<String, DataSource> targets = new HashMap<>();
        targets.put(null, tenantDataSource);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoutingDataSource(Optional::empty, targets, defaultTarget))
                .withMessage("targets must not contain a null route");
    }

    @Test
    void rejectsNullTargetDataSource() {
        Map<String, DataSource> targets = new HashMap<>();
        targets.put("tenant", null);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RoutingDataSource(Optional::empty, targets, defaultTarget))
                .withMessage("targets must not contain a null data source for route 'tenant'");
    }

    private static DataSource dataSourceReturning(Connection connection) throws SQLException {
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenReturn(connection);
        return dataSource;
    }
}