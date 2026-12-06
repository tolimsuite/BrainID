package cn.tolim.brainid.communal.authentication.core.session.policy;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.BadSqlGrammarException;

import java.util.concurrent.TimeUnit;

public class SessionPolicyProvider {

    public record Resolution(SessionPolicy policy, boolean stored) {
    }

    private static final Logger _logger = LoggerFactory.getLogger(SessionPolicyProvider.class);
    private static final String DEFAULT_KEY = "default";
    private static final int CACHE_SECONDS = 30;
    private static final int CACHE_MAXIMUM_SIZE = 10000;

    private final SessionPolicyStore policyStore;
    private final SessionPolicy defaults;
    private final Cache<String, Resolution> resolutions;

    public SessionPolicyProvider(SessionPolicyStore policyStore,
                                 int maxConcurrent,
                                 long idleTimeoutSeconds,
                                 long absoluteTimeoutSeconds) {
        this.policyStore = policyStore;
        this.defaults = new SessionPolicy(maxConcurrent, idleTimeoutSeconds, absoluteTimeoutSeconds);
        this.resolutions = Caffeine.newBuilder()
                .expireAfterWrite(CACHE_SECONDS, TimeUnit.SECONDS)
                .maximumSize(CACHE_MAXIMUM_SIZE)
                .build();
    }

    public SessionPolicy policy(String instId) {
        return resolve(instId).policy();
    }

    public Resolution resolve(String instId) {
        return resolutions.get(cacheKey(instId), key -> load(instId));
    }

    public void invalidate(String instId) {
        resolutions.invalidate(cacheKey(instId));
    }

    private Resolution load(String instId) {
        if (StringUtils.isBlank(instId)) {
            return new Resolution(defaults, false);
        }
        try {
            return policyStore.findActive(instId)
                    .map(policy -> new Resolution(new SessionPolicy(
                            policy.maxConcurrent(),
                            policy.idleTimeoutSeconds(),
                            policy.absoluteTimeoutSeconds()), true))
                    .orElseGet(() -> new Resolution(defaults, false));
        } catch (BadSqlGrammarException exception) {
            // The schema is provisioned externally, so a missing policy table falls back to configuration.
            _logger.warn("Session policy table is unavailable; using configured defaults", exception);
            return new Resolution(defaults, false);
        }
    }

    private String cacheKey(String instId) {
        return StringUtils.isBlank(instId) ? DEFAULT_KEY : instId;
    }
}