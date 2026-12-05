package cn.tolim.brainid.communal.data.risk;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

@Service
public class RateLimitRuleService {

    private static final Duration CACHE_TTL = Duration.ofSeconds(30);
    private static final String GLOBAL_INST_ID = "*";

    private final RateLimitRuleStore rateLimitRuleStore;
    private final Cache<String, Optional<RateLimitRule>> configuredRules = Caffeine.newBuilder()
            .expireAfterWrite(CACHE_TTL)
            .build();

    public RateLimitRuleService(RateLimitRuleStore rateLimitRuleStore) {
        this.rateLimitRuleStore = rateLimitRuleStore;
    }

    public RateLimitRule resolve(RateLimitScope scope, String instId) {
        Optional<RateLimitRule> configured = configuredRules.get(
                scope.name() + "|" + (instId == null ? "" : instId),
                key -> loadConfigured(scope, instId));
        return configured.orElseGet(() -> defaultRule(scope));
    }

    public RateLimitRule create(String instId, String name, String scope, int limitCount,
                                int windowSeconds, int status, String createdBy) {
        RateLimitScope rateLimitScope = requireScope(scope);
        if (status == 1 && rateLimitRuleStore.existsEnabled(instId, rateLimitScope, null)) {
            throw new ConflictException("RATE_LIMIT_DUPLICATE",
                    "An enabled rate limit already exists for scope " + rateLimitScope);
        }
        String id = WebContext.genId();
        rateLimitRuleStore.insert(new RateLimitRule(id, instId, name, rateLimitScope,
                limitCount, windowSeconds, status, createdBy, null));
        configuredRules.invalidateAll();
        return find(id, instId);
    }

    public RateLimitRule update(String id, String instId, String name, String scope,
                                int limitCount, int windowSeconds, int status) {
        find(id, instId);
        RateLimitScope rateLimitScope = requireScope(scope);
        if (status == 1 && rateLimitRuleStore.existsEnabled(instId, rateLimitScope, id)) {
            throw new ConflictException("RATE_LIMIT_DUPLICATE",
                    "An enabled rate limit already exists for scope " + rateLimitScope);
        }
        boolean updated = rateLimitRuleStore.update(new RateLimitRule(id, instId, name,
                rateLimitScope, limitCount, windowSeconds, status, null, null));
        if (!updated) {
            throw new NotFoundException("RATE_LIMIT_NOT_FOUND", "Rate limit was not found");
        }
        configuredRules.invalidateAll();
        return find(id, instId);
    }

    public void delete(String id, String instId) {
        if (!rateLimitRuleStore.delete(id, instId)) {
            throw new NotFoundException("RATE_LIMIT_NOT_FOUND", "Rate limit was not found");
        }
        configuredRules.invalidateAll();
    }

    public RateLimitRule find(String id, String instId) {
        return rateLimitRuleStore.find(id, instId)
                .orElseThrow(() -> new NotFoundException(
                        "RATE_LIMIT_NOT_FOUND", "Rate limit was not found"));
    }

    private Optional<RateLimitRule> loadConfigured(RateLimitScope scope, String instId) {
        Optional<RateLimitRule> exact = rateLimitRuleStore.findEnabled(scope, instId);
        if (exact.isPresent() || scope == RateLimitScope.GLOBAL) {
            return exact;
        }
        return rateLimitRuleStore.findEnabled(RateLimitScope.GLOBAL, instId);
    }

    private RateLimitRule defaultRule(RateLimitScope scope) {
        return switch (scope) {
            case LOGIN -> defaultRule(scope, 30, 60);
            case OTP -> defaultRule(scope, 10, 60);
            case TOKEN -> defaultRule(scope, 60, 60);
            case UC -> defaultRule(scope, 120, 60);
            case OPENAPI -> defaultRule(scope, 600, 60);
            case GLOBAL -> null;
        };
    }

    private RateLimitRule defaultRule(RateLimitScope scope, int limitCount, int windowSeconds) {
        return new RateLimitRule(null, GLOBAL_INST_ID,
                "default-" + scope.name().toLowerCase(Locale.ROOT), scope,
                limitCount, windowSeconds, 1, null, null);
    }

    private RateLimitScope requireScope(String scope) {
        if (scope == null) {
            throw new ValidationException("RATE_LIMIT_SCOPE_INVALID",
                    "Rate limit scope must not be blank");
        }
        try {
            return RateLimitScope.valueOf(scope.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("RATE_LIMIT_SCOPE_INVALID",
                    "Rate limit scope is not supported: " + scope, exception);
        }
    }
}