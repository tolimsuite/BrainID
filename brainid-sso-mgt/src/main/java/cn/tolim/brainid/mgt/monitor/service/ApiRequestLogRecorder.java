package cn.tolim.brainid.mgt.monitor.service;

import java.time.Clock;
import java.util.Optional;

import cn.tolim.brainid.communal.core.ipregion.IpRegion;
import cn.tolim.brainid.communal.core.ipregion.IpRegionResolver;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogEntity;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;

public final class ApiRequestLogRecorder {

    private static final Logger log = LoggerFactory.getLogger(ApiRequestLogRecorder.class);
    private static final int IDENTIFIER_MAX_LENGTH = 64;

    private final ApiRequestLogMapper mapper;
    private final IpRegionResolver regions;
    private final CryptoFacade crypto;
    private final Clock clock;

    public ApiRequestLogRecorder(
            ApiRequestLogMapper mapper, IpRegionResolver regions, CryptoFacade crypto, Clock clock) {
        this.mapper = mapper;
        this.regions = regions;
        this.crypto = crypto;
        this.clock = clock;
    }

    public void record(ApiRequestRecord record) {
        ApiRequestLogEntity entity = new ApiRequestLogEntity();
        entity.setOccurredAt(clock.instant());
        entity.setMethod(record.method());
        entity.setPath(record.path());
        entity.setStatus(record.status());
        entity.setDurationMs(record.durationMillis());
        entity.setClientIp(record.clientIp());
        entity.setUserId(identifier(record.userId()));
        entity.setAdminId(identifier(record.adminId()));
        entity.setTokenFingerprint(fingerprint(record.tokenValue()));
        entity.setRequestBody(ApiRequestPayloads.request(record.requestBody()));
        entity.setResponseBody(ApiRequestPayloads.response(record.responseBody()));
        resolveRegion(record.clientIp()).ifPresent(region -> {
            entity.setCountry(region.country());
            entity.setProvince(region.province());
            entity.setCity(region.city());
            entity.setIsp(region.isp());
        });
        try {
            mapper.insert(entity);
        } catch (DataAccessException e) {
            log.warn("failed to record api request path={} status={}", record.path(), record.status(), e);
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
        return Optional.of(new Geo(
                country,
                "中国".equals(country) ? text(resolved.get().province()) : null,
                text(resolved.get().city()),
                text(resolved.get().isp())));
    }

    private String fingerprint(String tokenValue) {
        String token = text(tokenValue);
        return token == null ? null : crypto.digests().sha256Hex(token.strip());
    }

    private static String identifier(String value) {
        String text = text(value);
        return text != null && text.length() > IDENTIFIER_MAX_LENGTH
                ? text.substring(0, IDENTIFIER_MAX_LENGTH)
                : text;
    }

    private static String text(String value) {
        return value == null || value.isBlank() || "0".equals(value) ? null : value;
    }

    private record Geo(String country, String province, String city, String isp) {
    }

    public record ApiRequestRecord(
            String method,
            String path,
            int status,
            long durationMillis,
            String clientIp,
            String requestBody,
            String responseBody,
            String tokenValue,
            String userId,
            String adminId) {
    }
}