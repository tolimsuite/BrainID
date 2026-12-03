package cn.tolim.brainid.communal.data.authz.decision.impl;

import cn.tolim.brainid.communal.data.authz.data.AuthzVersion;
import cn.tolim.brainid.communal.data.authz.data.AuthzVersionMapper;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersion;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Service
public class AuthorizationVersionServiceImpl implements AuthorizationVersionService {

    private static final long VERSION_CACHE_MAXIMUM_SIZE = 10_000;

    private final AuthzVersionMapper mapper;
    private final Cache<VersionKey, AuthorizationVersion> versionCache;

    public AuthorizationVersionServiceImpl(
            AuthzVersionMapper mapper,
            @Value("${brainid.authz.pdp.cache.version-ttl:PT1S}") Duration versionCacheTtl) {
        if (versionCacheTtl == null || versionCacheTtl.isNegative() || versionCacheTtl.isZero()) {
            throw new IllegalArgumentException(
                    "brainid.authz.pdp.cache.version-ttl must be positive: "
                            + versionCacheTtl);
        }
        this.mapper = mapper;
        this.versionCache = Caffeine.newBuilder()
                .maximumSize(VERSION_CACHE_MAXIMUM_SIZE)
                .expireAfterWrite(versionCacheTtl)
                .build();
    }

    @Override
    @Transactional
    public AuthorizationVersion read(String instId, String appId) {
        String requiredInstId = requireText("instId", instId);
        String requiredAppId = requireText("appId", appId);
        return versionCache.get(
                new VersionKey(requiredInstId, requiredAppId),
                this::load);
    }

    @Override
    @Transactional
    public AuthorizationVersion bumpTenant(String instId) {
        String requiredInstId = requireText("instId", instId);
        long tenantVersion = bump(
                requiredInstId, AuthzVersionMapper.SCOPE_TENANT, requiredInstId);
        versionCache.asMap().keySet()
                .removeIf(key -> key.instId().equals(requiredInstId));
        return new AuthorizationVersion(tenantVersion, 0);
    }

    @Override
    @Transactional
    public AuthorizationVersion bumpApp(String instId, String appId) {
        String requiredInstId = requireText("instId", instId);
        String requiredAppId = requireText("appId", appId);
        long appVersion = bump(
                requiredInstId, AuthzVersionMapper.SCOPE_APP, requiredAppId);
        versionCache.asMap().remove(new VersionKey(requiredInstId, requiredAppId));
        AuthzVersion tenant = requireVersion(
                requiredInstId, AuthzVersionMapper.SCOPE_TENANT, requiredInstId);
        return new AuthorizationVersion(
                requirePositive(tenant, "tenant"), appVersion);
    }

    @Override
    @Transactional
    public AuthorizationVersion bumpAll(String instId, String appId) {
        String requiredInstId = requireText("instId", instId);
        String requiredAppId = requireText("appId", appId);
        long tenantVersion = bump(
                requiredInstId, AuthzVersionMapper.SCOPE_TENANT, requiredInstId);
        long appVersion = bump(
                requiredInstId, AuthzVersionMapper.SCOPE_APP, requiredAppId);
        versionCache.asMap().keySet()
                .removeIf(key -> key.instId().equals(requiredInstId));
        return new AuthorizationVersion(tenantVersion, appVersion);
    }

    private AuthorizationVersion load(VersionKey key) {
        AuthzVersion tenant = requireVersion(
                key.instId(), AuthzVersionMapper.SCOPE_TENANT, key.instId());
        AuthzVersion app = requireVersion(
                key.instId(), AuthzVersionMapper.SCOPE_APP, key.appId());
        return new AuthorizationVersion(
                requirePositive(tenant, "tenant"),
                requirePositive(app, "app"));
    }

    private AuthzVersion requireVersion(
            String instId, String scope, String scopeId) {
        AuthzVersion version = findVersion(instId, scope, scopeId);
        if (version != null) {
            return version;
        }
        throw new IllegalStateException(
                "Authorization version was not found: " + scope + "/" + scopeId);
    }

    private AuthzVersion findVersion(String instId, String scope, String scopeId) {
        return mapper.findVersion(instId, scope, scopeId);
    }

    private long bump(String instId, String scope, String scopeId) {
        long version = mapper.bumpVersion(instId, scope, scopeId);
        if (version <= 0) {
            throw new IllegalStateException(
                    "Authorization version bump returned an invalid value: "
                            + scope + "/" + scopeId + "=" + version);
        }
        return version;
    }

    private long requirePositive(AuthzVersion version, String scope) {
        if (version.getVersion() <= 0) {
            throw new IllegalStateException(
                    "Authorization " + scope + " version must be positive: "
                            + version.getVersion());
        }
        return version.getVersion();
    }

    private static String requireText(String parameter, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    parameter + " must not be null or blank: '" + value + "'");
        }
        return value;
    }

    private record VersionKey(String instId, String appId) {
    }
}
