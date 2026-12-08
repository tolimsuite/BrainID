package cn.tolim.brainid.communal.datasource.routing;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

import cn.tolim.brainid.communal.datasource.router.DataSourceRouter;

public final class RoutingDataSource extends AbstractRoutingDataSource {

    private final DataSourceRouter router;

    public RoutingDataSource(DataSourceRouter router, Map<String, DataSource> targets, DataSource defaultTarget) {
        if (router == null) {
            throw new IllegalArgumentException("router must not be null");
        }
        if (targets == null) {
            throw new IllegalArgumentException("targets must not be null");
        }
        if (defaultTarget == null) {
            throw new IllegalArgumentException("defaultTarget must not be null");
        }
        this.router = router;
        setTargetDataSources(copyTargets(targets));
        setDefaultTargetDataSource(defaultTarget);
        afterPropertiesSet();
    }

    @Override
    protected Object determineCurrentLookupKey() {
        return router.currentRoute().orElse(null);
    }

    private static Map<Object, Object> copyTargets(Map<String, DataSource> targets) {
        Map<Object, Object> copy = new LinkedHashMap<>(targets.size());
        targets.forEach((route, dataSource) -> {
            if (route == null) {
                throw new IllegalArgumentException("targets must not contain a null route");
            }
            if (dataSource == null) {
                throw new IllegalArgumentException(
                        "targets must not contain a null data source for route '" + route + "'");
            }
            copy.put(route, dataSource);
        });
        return copy;
    }
}