package cn.tolim.brainid.communal.data.authz.decision.impl;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessResult;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationDecisionService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSnapshot;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSubject;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersion;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.DataDecision;
import cn.tolim.brainid.communal.data.authz.decision.DataObligation;
import cn.tolim.brainid.communal.data.authz.decision.DataPolicyEvaluator;
import cn.tolim.brainid.communal.data.authz.decision.DataRequest;
import cn.tolim.brainid.communal.data.authz.decision.DatasetGrant;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionItem;
import cn.tolim.brainid.communal.data.authz.decision.DecisionItemResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import cn.tolim.brainid.communal.data.authz.decision.DecisionRequest;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.authz.decision.DecisionVersion;
import cn.tolim.brainid.communal.data.authz.decision.EffectiveGrant;
import cn.tolim.brainid.communal.data.authz.decision.EffectiveGrantQuery;
import cn.tolim.brainid.communal.data.authz.decision.GrantSource;
import cn.tolim.brainid.communal.data.authz.decision.ResourceAttribute;
import cn.tolim.brainid.communal.data.authz.decision.SourceType;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class AuthorizationDecisionServiceImpl implements AuthorizationDecisionService {

    private static final String RESOURCE_PREFIX = "resource.";
    private static final int MAX_CODE_LENGTH = 200;
    private static final int SNAPSHOT_PERMISSION_LIMIT = 500;
    private static final long CACHE_MAXIMUM_SIZE = 10_000;

    private static final Pattern CODE =
            Pattern.compile("^[a-z][a-z0-9_.:-]{1,199}$");
    private static final Pattern DATASET =
            Pattern.compile("^[a-z][a-z0-9_]{1,63}$");
    private static final Pattern ACTION =
            Pattern.compile("^[a-z][a-z0-9_]{0,19}$");
    private static final Pattern ATTRIBUTE_NAME =
            Pattern.compile("^resource\\.[a-z][a-zA-Z0-9_]{0,63}$");
    private static final Comparator<GrantSource> SOURCE_ORDER =
            Comparator.comparing(GrantSource::type)
                    .thenComparing(GrantSource::id)
                    .thenComparing(GrantSource::code)
                    .thenComparing(GrantSource::name,
                            Comparator.nullsFirst(String::compareTo));

    private final ApplicationAccessService applicationAccessService;
    private final EffectiveGrantQuery effectiveGrantQuery;
    private final DataPolicyEvaluator dataPolicyEvaluator;
    private final AuthorizationVersionService authorizationVersionService;
    private final JdbcTemplate jdbcTemplate;
    private final int maxBatch;
    private final int maxAttributes;
    private final Cache<GrantCacheKey, List<EffectiveGrant>> grantCache;
    private final Cache<DataCacheKey, DataDecision> dataCache;

    public AuthorizationDecisionServiceImpl(
            ApplicationAccessService applicationAccessService,
            EffectiveGrantQuery effectiveGrantQuery,
            DataPolicyEvaluator dataPolicyEvaluator,
            AuthorizationVersionService authorizationVersionService,
            JdbcTemplate jdbcTemplate,
            @Value("${brainid.authz.pdp.max-batch:50}") int maxBatch,
            @Value("${brainid.authz.data.max-attr:32}") int maxAttributes,
            @Value("${brainid.authz.pdp.cache.grant-ttl:PT5M}") Duration cacheTtl) {
        if (maxBatch < 1) {
            throw new IllegalArgumentException(
                    "brainid.authz.pdp.max-batch must be positive: " + maxBatch);
        }
        if (maxAttributes < 1) {
            throw new IllegalArgumentException(
                    "brainid.authz.data.max-attr must be positive: " + maxAttributes);
        }
        if (cacheTtl == null || cacheTtl.isNegative() || cacheTtl.isZero()) {
            throw new IllegalArgumentException(
                    "brainid.authz.pdp.cache.grant-ttl must be positive: " + cacheTtl);
        }
        this.applicationAccessService = applicationAccessService;
        this.effectiveGrantQuery = effectiveGrantQuery;
        this.dataPolicyEvaluator = dataPolicyEvaluator;
        this.authorizationVersionService = authorizationVersionService;
        this.jdbcTemplate = jdbcTemplate;
        this.maxBatch = maxBatch;
        this.maxAttributes = maxAttributes;
        this.grantCache = Caffeine.newBuilder()
                .maximumSize(CACHE_MAXIMUM_SIZE)
                .expireAfterWrite(cacheTtl)
                .build();
        this.dataCache = Caffeine.newBuilder()
                .maximumSize(CACHE_MAXIMUM_SIZE)
                .expireAfterWrite(cacheTtl)
                .build();
    }

    @Override
    public DecisionResult decide(DecisionContext context, DecisionRequest request) {
        validateContext(context);
        validateRequest(request);

        ApplicationAccessResult access = applicationAccessService.check(
                context.instId(),
                context.appId(),
                context.userId(),
                context.administrator());
        AuthorizationVersion version = authorizationVersionService.read(
                context.instId(), context.appId());
        AuthorizationSubject subject = subject(context);

        if (!access.allowed() || !context.subjectEnabled()) {
            DecisionReason reason = access.allowed()
                    ? DecisionReason.SUBJECT_DISABLED
                    : access.reason();
            return deniedDecision(context, request, access.application(), subject, reason, version);
        }

        List<EffectiveGrant> grants = effectiveGrants(context, version);
        Map<String, List<GrantSource>> sourcesByCode = sourcesByCode(grants);
        List<DecisionItemResult> results = new ArrayList<>(request.requests().size());
        for (DecisionItem item : request.requests()) {
            List<GrantSource> sources = request.includeProvenance()
                    ? sourcesByCode.getOrDefault(item.code(), List.of())
                    : List.of();
            if (!sourcesByCode.containsKey(item.code())) {
                results.add(new DecisionItemResult(
                        item.code(), false, List.of(DecisionReason.NOT_GRANTED),
                        sources, null));
                continue;
            }
            results.add(functionResult(context, access.application(), item, sources, version));
        }
        return result(request.mode(), subject, access.application(), results, version);
    }

    @Override
    public AuthorizationSnapshot snapshot(DecisionContext context) {
        validateContext(context);

        ApplicationAccessResult access = applicationAccessService.check(
                context.instId(),
                context.appId(),
                context.userId(),
                context.administrator());
        if (!access.allowed() || !context.subjectEnabled()) {
            DecisionReason reason = access.allowed()
                    ? DecisionReason.SUBJECT_DISABLED
                    : access.reason();
            throw new AccessDeniedException(
                    "Application access denied: " + reason);
        }

        AuthorizationVersion version = authorizationVersionService.read(
                context.instId(), context.appId());
        List<EffectiveGrant> grants = effectiveGrants(context, version);
        Set<String> permissions = new LinkedHashSet<>();
        Set<GrantSource> roles = new LinkedHashSet<>();
        Set<GrantSource> groups = new LinkedHashSet<>();
        for (EffectiveGrant grant : grants) {
            permissions.add(grant.code());
            if (grant.source().type() == SourceType.ROLE) {
                roles.add(grant.source());
            } else {
                groups.add(grant.source());
            }
        }
        List<String> sortedPermissions = permissions.stream().sorted().toList();
        boolean truncated = sortedPermissions.size() > SNAPSHOT_PERMISSION_LIMIT;
        if (truncated) {
            sortedPermissions = sortedPermissions.subList(0, SNAPSHOT_PERMISSION_LIMIT);
        }
        return new AuthorizationSnapshot(
                access.application().appId(),
                access.application().appName(),
                access.application().accessMode(),
                sortedPermissions,
                roles.stream().sorted(SOURCE_ORDER).toList(),
                groups.stream().sorted(SOURCE_ORDER).toList(),
                datasetGrants(context, access.application()),
                new DecisionVersion(version.tenant(), version.app()),
                truncated);
    }

    private DecisionItemResult functionResult(
            DecisionContext context,
            AuthorizationApplication application,
            DecisionItem item,
            List<GrantSource> sources,
            AuthorizationVersion version) {
        if (item.data() == null) {
            return new DecisionItemResult(item.code(), true, List.of(), sources, null);
        }
        DataRequest normalized = normalize(item.data());
        DataDecision decision = dataDecision(context, application, normalized, version);
        if (!decision.allowed()) {
            return new DecisionItemResult(
                    item.code(), false, List.of(decision.reason()), sources, null);
        }
        DataObligation obligation = decision.obligation();
        return new DecisionItemResult(item.code(), true, List.of(), sources, obligation);
    }

    private DataDecision dataDecision(
            DecisionContext context,
            AuthorizationApplication application,
            DataRequest request,
            AuthorizationVersion version) {
        DataCacheKey key = new DataCacheKey(
                context, version.tenant(), version.app(), request);
        DataDecision cached = dataCache.getIfPresent(key);
        if (cached != null) {
            return cached;
        }
        DataDecision decision = dataPolicyEvaluator.evaluate(context, application, request);
        if (decision.allowed()) {
            dataCache.put(key, decision);
        }
        return decision;
    }

    private List<EffectiveGrant> effectiveGrants(
            DecisionContext context, AuthorizationVersion version) {
        GrantCacheKey key = new GrantCacheKey(
                context.instId(),
                context.appId(),
                context.userId(),
                version.tenant(),
                version.app());
        return grantCache.get(key, ignored -> effectiveGrantQuery.findEffectiveGrants(
                context.instId(), context.appId(), context.userId()));
    }

    private List<DatasetGrant> datasetGrants(
            DecisionContext context, AuthorizationApplication application) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                select dataset, count(*) as policy_count
                from brainid_data_policy
                where instid = ?
                  and appid = ?
                  and status = 1
                group by dataset
                order by dataset
                """,
                context.instId(), context.appId());
        List<DatasetGrant> grants = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            grants.add(new DatasetGrant(
                    (String) row.get("dataset"),
                    application.dataDefault(),
                    ((Number) row.get("policy_count")).intValue()));
        }
        return List.copyOf(grants);
    }

    private Map<String, List<GrantSource>> sourcesByCode(List<EffectiveGrant> grants) {
        Map<String, LinkedHashSet<GrantSource>> collected = new LinkedHashMap<>();
        for (EffectiveGrant grant : grants) {
            collected.computeIfAbsent(grant.code(), ignored -> new LinkedHashSet<>())
                    .add(grant.source());
        }
        Map<String, List<GrantSource>> result = new LinkedHashMap<>();
        for (Map.Entry<String, LinkedHashSet<GrantSource>> entry : collected.entrySet()) {
            result.put(
                    entry.getKey(),
                    entry.getValue().stream().sorted(SOURCE_ORDER).toList());
        }
        return result;
    }

    private DecisionResult deniedDecision(
            DecisionContext context,
            DecisionRequest request,
            AuthorizationApplication application,
            AuthorizationSubject subject,
            DecisionReason reason,
            AuthorizationVersion version) {
        List<DecisionItemResult> results = request.requests().stream()
                .map(item -> new DecisionItemResult(
                        item.code(), false, List.of(reason), List.of(), null))
                .toList();
        return result(request.mode(), subject, application, results, version);
    }

    private DecisionResult result(
            DecisionMode mode,
            AuthorizationSubject subject,
            AuthorizationApplication application,
            List<DecisionItemResult> results,
            AuthorizationVersion version) {
        boolean allowed = mode == DecisionMode.ALL
                ? results.stream().allMatch(DecisionItemResult::allowed)
                : results.stream().anyMatch(DecisionItemResult::allowed);
        return new DecisionResult(
                allowed,
                mode,
                subject,
                application,
                results,
                new DecisionVersion(version.tenant(), version.app()),
                OffsetDateTime.now());
    }

    private AuthorizationSubject subject(DecisionContext context) {
        String username = context.username() == null || context.username().isBlank()
                ? context.userId()
                : context.username();
        return new AuthorizationSubject(
                context.userId(),
                username,
                context.displayName(),
                context.departmentId(),
                context.instId(),
                context.administrator(),
                context.subjectEnabled());
    }

    private DataRequest normalize(DataRequest request) {
        List<ResourceAttribute> attributes = request.attributes().stream()
                .map(attribute -> new ResourceAttribute(
                        stripResourcePrefix(attribute.name()), attribute.value()))
                .toList();
        return new DataRequest(request.dataset(), request.action(), attributes);
    }

    private String stripResourcePrefix(String name) {
        return name.substring(RESOURCE_PREFIX.length());
    }

    private void validateContext(DecisionContext context) {
        if (context == null) {
            throw invalid("decision context is required");
        }
        requireText("appId", context.appId());
        requireText("instId", context.instId());
        requireText("userId", context.userId());
    }

    private void validateRequest(DecisionRequest request) {
        if (request == null) {
            throw invalid("decision request is required");
        }
        List<DecisionItem> items = request.requests();
        if (items.isEmpty() || items.size() > maxBatch) {
            throw invalid(
                    "requests must contain between 1 and " + maxBatch + " items");
        }
        Set<String> codes = new LinkedHashSet<>();
        for (DecisionItem item : items) {
            validateCode(item.code());
            if (!codes.add(item.code())) {
                throw invalid("duplicate request code: " + item.code());
            }
            if (item.data() != null) {
                validateData(item.data());
            }
        }
    }

    private void validateCode(String code) {
        if (code == null
                || code.length() > MAX_CODE_LENGTH
                || !CODE.matcher(code).matches()) {
            throw invalid("request code is invalid: '" + code + "'");
        }
    }

    private void validateData(DataRequest data) {
        if (data.dataset() == null || !DATASET.matcher(data.dataset()).matches()) {
            throw invalid("dataset is invalid: '" + data.dataset() + "'");
        }
        if (data.action() == null || !ACTION.matcher(data.action()).matches()) {
            throw invalid("action is invalid: '" + data.action() + "'");
        }
        if (data.attributes().size() > maxAttributes) {
            throw invalid(
                    "attributes must not contain more than " + maxAttributes + " entries");
        }
        Set<String> names = new LinkedHashSet<>();
        for (ResourceAttribute attribute : data.attributes()) {
            if (!ATTRIBUTE_NAME.matcher(attribute.name()).matches()) {
                throw invalid("attribute name is invalid: '" + attribute.name() + "'");
            }
            if (!names.add(stripResourcePrefix(attribute.name()))) {
                throw invalid("duplicate attribute name: '" + attribute.name() + "'");
            }
        }
    }

    private void requireText(String parameter, String value) {
        if (value == null || value.isBlank()) {
            throw invalid(parameter + " must not be null or blank");
        }
    }

    private ValidationException invalid(String message) {
        return new ValidationException("AUTHORIZATION_INPUT_INVALID", message);
    }

    private record GrantCacheKey(
            String instId,
            String appId,
            String userId,
            long tenantVersion,
            long appVersion) {
    }

    private record DataCacheKey(
            DecisionContext context,
            long tenantVersion,
            long appVersion,
            DataRequest request) {
    }
}
