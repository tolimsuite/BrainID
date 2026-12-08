package cn.tolim.brainid.mgt.monitor.service;

import java.time.Clock;
import java.util.Optional;

import cn.tolim.brainid.communal.core.ipregion.IpRegion;
import cn.tolim.brainid.communal.core.ipregion.IpRegionResolver;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogEntity;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;

public final class ApiRequestLogRecorder {

    private static final Logger log = LoggerFactory.getLogger(ApiRequestLogRecorder.class);

    private final ApiRequestLogMapper mapper;
    private final IpRegionResolver regions;
    private final Clock clock;

    public ApiRequestLogRecorder(ApiRequestLogMapper mapper, IpRegionResolver regions, Clock clock) {
        this.mapper = mapper;
        this.regions = regions;
        this.clock = clock;
    }

    public void record(String method, String path, int status, long durationMillis, String clientIp) {
        ApiRequestLogEntity entity = new ApiRequestLogEntity();
        entity.setOccurredAt(clock.instant());
        entity.setMethod(method);
        entity.setPath(path);
        entity.setStatus(status);
        entity.setDurationMs(durationMillis);
        entity.setClientIp(clientIp);
        resolveRegion(clientIp).ifPresent(region -> {
            entity.setCountry(region.country());
            entity.setProvince(region.province());
        });
        try {
            mapper.insert(entity);
        } catch (DataAccessException e) {
            log.warn("failed to record api request path={} status={}", path, status, e);
        }
    }

    private Optional<Geo> resolveRegion(String clientIp) {
        if (clientIp == null) {
            return Optional.empty();
        }
        Optional<IpRegion> resolved = regions.resolve(clientIp);
        if (resolved.isEmpty() || resolved.get().isReserved()) {
            return Optional.empty();
        }
        String country = text(resolved.get().country());
        if (country == null) {
            return Optional.empty();
        }
        String province = "中国".equals(country) ? text(resolved.get().province()) : null;
        return Optional.of(new Geo(country, province));
    }

    private static String text(String value) {
        return value == null || value.isBlank() || "0".equals(value) ? null : value;
    }

    private record Geo(String country, String province) {
    }
}